package com.careeros.careeros_backend.service;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** In-memory, bounded GitHub ZIP review. Never extracts paths, executes code or emits raw content. */
final class PublicArchiveInspector {
    static final int MAX_COMPRESSED=8*1024*1024, MAX_EXPANDED=32*1024*1024, MAX_ENTRIES=5000, MAX_INSPECTED=300;
    record Expected(String sha,long size,PublicSourceInspector.Candidate candidate){}
    record Result(int implementation,int tests,int meaningfulImplementation,int meaningfulTests,List<String> kinds,List<String> indicators,boolean partial,PublicReadmeInspector.Result readme,PublicRepositoryEvidenceService.ScopeCoverage scopeCoverage){}
    // Aggregate reasons only. No paths, contents or hashes leave this inspector.
    private enum Reason { DEPENDENCY_VENDOR, EXCLUDED, UNSUPPORTED, EMPTY, OVERSIZE, DUPLICATE, CAP, MISSING, UNAVAILABLE, INSPECTED }
    private static Reason nonCandidate(String path){
        String lower=path.toLowerCase(Locale.ROOT);
        if(Arrays.stream(lower.split("/")).anyMatch(p->Set.of("node_modules","vendor","vendors","third_party","third-party","external","bower_components","venv","virtualenv","env","site-packages","dist-packages").contains(p)))return Reason.DEPENDENCY_VENDOR;
        return lower.matches(".*\\.(?:java|py|js|jsx|ts|tsx)$")?Reason.EXCLUDED:Reason.UNSUPPORTED;
    }
    private static Reason staticReason(String path,Expected ex){
        if(ex.candidate==null)return nonCandidate(path);
        if(ex.size==0)return Reason.EMPTY;
        if(ex.size>PublicSourceInspector.MAX_BYTES)return Reason.OVERSIZE;
        return null;
    }
    static PublicRepositoryEvidenceService.ScopeCoverage unavailableCoverage(Map<String,Expected> expected){
        Map<Reason,Integer> counts=new EnumMap<>(Reason.class);
        expected.forEach((path,ex)->{
            Reason r=staticReason(path,ex);
            counts.merge(r==null?Reason.UNAVAILABLE:r,1,Integer::sum);
        });
        return scope(expected,counts);
    }
    private static PublicRepositoryEvidenceService.ScopeCoverage scope(Map<String,Expected> expected, Map<Reason,Integer> counts){
        int candidates=(int)expected.values().stream().filter(x->x.candidate!=null).count();
        return new PublicRepositoryEvidenceService.ScopeCoverage(expected.size(),candidates,counts.getOrDefault(Reason.INSPECTED,0),
            counts.getOrDefault(Reason.DEPENDENCY_VENDOR,0),counts.getOrDefault(Reason.EXCLUDED,0),counts.getOrDefault(Reason.UNSUPPORTED,0),
            counts.getOrDefault(Reason.EMPTY,0),counts.getOrDefault(Reason.OVERSIZE,0),counts.getOrDefault(Reason.DUPLICATE,0),counts.getOrDefault(Reason.CAP,0),counts.getOrDefault(Reason.MISSING,0),counts.getOrDefault(Reason.UNAVAILABLE,0));
    }
    private record Central(String name,long size,boolean directory){}
    private static IllegalArgumentException bad(){return new IllegalArgumentException("Archive outside supported review bounds");}
    private static long uint(ByteBuffer b){return Integer.toUnsignedLong(b.getInt());}
    private static int ushort(ByteBuffer b){return Short.toUnsignedInt(b.getShort());}
    private static boolean safe(String name){
        if(name.length()>512||!name.matches("[A-Za-z0-9_. /-]+")||name.startsWith("/")||name.contains("//")||name.contains("\\")||name.split("/").length>32)return false;
        for(String part:name.split("/"))if(part.equals(".")||part.equals("..")||part.isBlank())return false;
        return true;
    }
    // Check central directory Unix file types, duplicate and path names, size and entry count
    // BEFORE inflating anything. ZIP64, encryption, unusual methods and trailing bytes rejected.
    static Map<String,Central> central(byte[] zip){
        if(zip.length<22||zip.length>MAX_COMPRESSED)throw bad();
        var b=ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN);
        int end=-1;
        for(int i=zip.length-22;i>=Math.max(0,zip.length-65557);i--)
            if(b.getInt(i)==0x06054b50&&i+22+Short.toUnsignedInt(b.getShort(i+20))==zip.length){end=i;break;}
        if(end<0)throw bad();
        b.position(end+4);if(ushort(b)!=0||ushort(b)!=0)throw bad();
        int count=ushort(b);if(count!=ushort(b)||count>MAX_ENTRIES)throw bad();
        long bytes=uint(b),offset=uint(b);if(offset+bytes!=end||offset>Integer.MAX_VALUE)throw bad();b.position((int)offset);
        Map<String,Central> names=new LinkedHashMap<>();long total=0;
        for(int i=0;i<count;i++){
            if(b.remaining()<46||b.getInt()!=0x02014b50)throw bad();
            int made=ushort(b);ushort(b);int flags=ushort(b),method=ushort(b);
            if((flags&1)!=0||(method!=0&&method!=8))throw bad();
            b.position(b.position()+8);long compressed=uint(b),size=uint(b);
            int n=ushort(b),extra=ushort(b),comment=ushort(b);if(ushort(b)!=0)throw bad();ushort(b);
            long attrs=uint(b),local=uint(b);
            if(n==0||n+extra+comment>b.remaining()||local>=offset||compressed>MAX_COMPRESSED||size>MAX_EXPANDED||(total+=size)>MAX_EXPANDED)throw bad();
            byte[] nameBytes=new byte[n];b.get(nameBytes);String name=new String(nameBytes,StandardCharsets.UTF_8);
            boolean dir=name.endsWith("/");long type=(attrs>>>16)&0170000;
            if((made>>>8)==3&&type!=0&&type!=(dir?0040000:0100000))throw bad();
            if(!safe(name)||names.putIfAbsent(name,new Central(name,size,dir))!=null||dir&&size!=0)throw bad();
            b.position(b.position()+extra+comment);
        }
        if(b.position()!=end)throw bad();
        return names;
    }
    static Result inspect(byte[] zip,Map<String,Expected> expected,int candidateCount,long deadline)throws Exception{
        Map<String,Central> remaining=central(zip);
        String readmePath=PublicReadmeInspector.rootPath(expected.keySet());
        Expected readmeExpected=readmePath==null?null:expected.get(readmePath);
        var readme=PublicReadmeInspector.status(readmeExpected==null?"NO_ROOT_README":readmeExpected.size==0?"EMPTY":readmeExpected.size>PublicReadmeInspector.MAX_BYTES?"TOO_LARGE":"UNAVAILABLE");
        String prefix=null;Set<String> hashes=new HashSet<>(),seenTreePaths=new HashSet<>();
        int implementation=0,tests=0,meaningfulImpl=0,meaningfulTests=0,attempted=0;long total=0;Map<Reason,Integer> counts=new EnumMap<>(Reason.class);
        boolean partial=false;Set<String> kinds=new LinkedHashSet<>(),indicators=new LinkedHashSet<>();
        byte[] buffer=new byte[8192];
        try(ZipInputStream stream=new ZipInputStream(new ByteArrayInputStream(zip),StandardCharsets.UTF_8)){
            for(ZipEntry e;(e=stream.getNextEntry())!=null;){
                if(System.nanoTime()>=deadline)throw bad();
                Central c=remaining.remove(e.getName());if(c==null||c.directory!=e.isDirectory())throw bad();
                int slash=c.name.indexOf('/');if(slash<1)throw bad();
                String root=c.name.substring(0,slash+1);
                if(prefix==null)prefix=root;else if(!prefix.equals(root))throw bad();
                String path=c.name.substring(slash+1);
                Expected ex=expected.get(path);
                boolean collectReadme=ex!=null&&path.equals(readmePath)&&ex.size>0&&ex.size<=PublicReadmeInspector.MAX_BYTES;
                Reason reason=ex==null?null:staticReason(path,ex);
                if(ex!=null&&reason==null)reason=hashes.contains(ex.sha)?Reason.DUPLICATE:attempted>=MAX_INSPECTED?Reason.CAP:null;
                boolean collect=collectReadme||ex!=null&&reason==null;
                if(!c.directory&&(ex==null||ex.size!=c.size))throw bad();
                if(!c.directory)seenTreePaths.add(path);
                ByteArrayOutputStream out=collect?new ByteArrayOutputStream((int)ex.size):null;
                long actual=0;
                for(int n;(n=stream.read(buffer))!=-1;){
                    actual+=n;total+=n;if(actual>c.size||total>MAX_EXPANDED||System.nanoTime()>=deadline)throw bad();
                    if(out!=null)out.write(buffer,0,n);
                }
                if(actual!=c.size)throw bad();
                if(c.directory)continue;
                if(out!=null){
                    byte[] content=out.toByteArray();
                    try{
                        if(!PublicRepositoryEvidenceService.gitBlobSha(content).equals(ex.sha))throw new IOException("Archive blob mismatch");
                        try{
                        if(collectReadme){readme=PublicReadmeInspector.inspect(content);counts.merge(reason==null?Reason.UNAVAILABLE:reason,1,Integer::sum);continue;}
                        attempted++;
                        List<String> labels=PublicSourceInspector.inspect(ex.candidate,content);hashes.add(ex.sha);reason=Reason.INSPECTED;
                        if(ex.candidate.test()){tests++;if(!labels.isEmpty())meaningfulTests++;}
                        else {implementation++;if(labels.stream().anyMatch(x->x.endsWith("_IMPLEMENTATION")||x.endsWith("_ML_WORKFLOW")||x.endsWith("_DATA_TRANSFORM")||x.endsWith("_EVALUATION")||x.endsWith("_UI_STATE")||x.endsWith("_API_CALL")||x.endsWith("_VALIDATION")||x.endsWith("_ERROR_HANDLING")||x.equals("PY_PERSISTENCE")||x.equals("JS_PERSISTENCE")))meaningfulImpl++;}
                        indicators.addAll(labels);kinds.add(ex.candidate.language()+" "+ex.candidate.kind().name().toLowerCase(Locale.ROOT)+" sample");
                        }catch(Exception x){partial=true;if(reason==null)reason=Reason.UNAVAILABLE;}
                    }finally{Arrays.fill(content,(byte)0);}
                }
                counts.merge(reason==null?Reason.UNAVAILABLE:reason,1,Integer::sum);
            }
        }finally{Arrays.fill(buffer,(byte)0);}
        if(!remaining.isEmpty())throw bad();
        if(implementation+tests<candidateCount||!seenTreePaths.equals(expected.keySet()))partial=true;
        expected.forEach((path,ex)->{
            if(seenTreePaths.contains(path))return;
            // Candidate files omitted from the ZIP are missing, regardless of size.
            counts.merge(ex.candidate==null?nonCandidate(path):Reason.MISSING,1,Integer::sum);
        });
        return new Result(implementation,tests,meaningfulImpl,meaningfulTests,List.copyOf(kinds),List.copyOf(indicators),partial,readme,scope(expected,counts));
    }
}
