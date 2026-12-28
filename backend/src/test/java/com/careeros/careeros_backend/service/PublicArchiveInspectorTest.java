package com.careeros.careeros_backend.service;

import org.junit.jupiter.api.Test;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;

class PublicArchiveInspectorTest {
    static byte[] zip(Map<String,byte[]> files)throws Exception{
        var bytes=new ByteArrayOutputStream();
        try(var zip=new ZipOutputStream(bytes)){
            for(var e:files.entrySet()){zip.putNextEntry(new ZipEntry(e.getKey()));zip.write(e.getValue());zip.closeEntry();}
        }
        return bytes.toByteArray();
    }
    static Map<String,PublicArchiveInspector.Expected> expected(Map<String,byte[]> files)throws Exception{
        var map=new LinkedHashMap<String,PublicArchiveInspector.Expected>();
        for(var e:files.entrySet()){String path=e.getKey().substring(e.getKey().indexOf('/')+1);map.put(path,new PublicArchiveInspector.Expected(PublicRepositoryEvidenceService.gitBlobSha(e.getValue()),e.getValue().length,PublicSourceInspector.candidate(path)));}
        return map;
    }
    static long deadline(){return System.nanoTime()+60_000_000_000L;}
    @Test void actualSourceCountAndNoRawContent()throws Exception{
        var files=new LinkedHashMap<String,byte[]>();
        files.put("sample/src/main/java/Example.java","class Example { public int convert(int value) { if(value<0) throw new IllegalArgumentException(); return value+1; } }".getBytes(StandardCharsets.UTF_8));
        files.put("sample/src/test/java/ExampleTest.java","class ExampleTest { @Test void check(){ assertEquals(2,1+1); } }".getBytes(StandardCharsets.UTF_8));
        files.put("sample/src/main/java/Empty.java","class Empty {}".getBytes(StandardCharsets.UTF_8));
        files.put("sample/src/main/java/config/credentials.java","SECRET_FIXTURE".getBytes(StandardCharsets.UTF_8));
        var result=PublicArchiveInspector.inspect(zip(files),expected(files),3,deadline());
        assertEquals(2,result.implementation());assertEquals(1,result.tests());assertEquals(1,result.meaningfulImplementation());assertEquals(1,result.meaningfulTests());assertFalse(result.partial());
        assertFalse(result.toString().contains("SECRET_FIXTURE"));assertFalse(result.toString().contains("Example.java"));
    }
    @Test void traversalAndUnlistedEntriesFailClosed()throws Exception{
        byte[] small={1,2};assertThrows(IllegalArgumentException.class,()->PublicArchiveInspector.inspect(zip(Map.of("sample/../escape.java",small)),Map.of(),0,deadline()));
        assertThrows(IllegalArgumentException.class,()->PublicArchiveInspector.inspect(zip(Map.of("sample/not-in-tree.java",small)),Map.of(),0,deadline()));
    }
    @Test void mismatchedContentAndSymlinkModeRejected()throws Exception{
        String path="sample/src/main/java/A.java";byte[] small="class A {}".getBytes(StandardCharsets.UTF_8),other="class B {}".getBytes(StandardCharsets.UTF_8);
        assertThrows(IOException.class,()->PublicArchiveInspector.inspect(zip(Map.of(path,small)),expected(Map.of(path,other)),1,deadline()));
        byte[] data=zip(Map.of(path,small));var b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        for(int i=0;i<data.length-46;i++)if(b.getInt(i)==0x02014b50){b.putShort(i+4,(short)0x0314);b.putInt(i+38,0120777<<16);break;}
        assertThrows(IllegalArgumentException.class,()->PublicArchiveInspector.inspect(data,expected(Map.of(path,small)),1,deadline()));
    }
    @Test void expandedLimitAndExpiredDeadlineCheck()throws Exception{
        byte[] data=zip(Map.of("sample/too-large.txt",new byte[PublicArchiveInspector.MAX_EXPANDED+1]));
        assertThrows(IllegalArgumentException.class,()->PublicArchiveInspector.inspect(data,Map.of(),0,deadline()));
        assertThrows(IllegalArgumentException.class,()->PublicArchiveInspector.inspect(zip(Map.of("sample/a.txt",new byte[]{1})),Map.of(),0,0));
    }
    @Test void onlyExactCommitPinnedRedirectAllowed(){
        var repo=new PublicRepositoryEvidenceService.Repo("owner","repo");String sha="a".repeat(40);
        assertTrue(PublicRepositoryEvidenceService.safeArchiveRedirect(repo,sha,URI.create("https://codeload.github.com/OWNER/repo/legacy.zip/"+sha)));
        for(String u:List.of("https://evil.test/owner/repo/legacy.zip/"+sha,"https://codeload.github.com/owner/other/legacy.zip/"+sha,"https://codeload.github.com/owner/repo/zip/main","https://codeload.github.com/owner/repo/zip/"+sha+"?token=x","http://codeload.github.com/owner/repo/zip/"+sha))
            assertFalse(PublicRepositoryEvidenceService.safeArchiveRedirect(repo,sha,URI.create(u)));
    }
    @Test void namedDjangoApplicationArchiveFindsActualCodeAndTests()throws Exception{
        Map<String,byte[]> files=new LinkedHashMap<>();
        files.put("sample/catalog/models.py","from django.db import models\nclass Book(models.Model):\n    name = models.CharField(max_length=20)\n    def label(self):\n        return self.name".getBytes(StandardCharsets.UTF_8));
        files.put("sample/catalog/views.py","from django.shortcuts import render\ndef index(request):\n    rows = Book.objects.all()\n    return render(request, 'fictional', rows)".getBytes(StandardCharsets.UTF_8));
        files.put("sample/catalog/tests/test_views.py","from django.test import TestCase\nclass ViewTest(TestCase):\n    def test_list(self):\n        self.assertEqual(1, 1)".getBytes(StandardCharsets.UTF_8));
        files.put("sample/locallibrary/settings.py","SECRET_FIXTURE".getBytes(StandardCharsets.UTF_8));
        files.put("sample/catalog/migrations/0001_initial.py","SECRET_FIXTURE".getBytes(StandardCharsets.UTF_8));
        var result=PublicArchiveInspector.inspect(zip(files),expected(files),3,deadline());
        assertEquals(2,result.implementation());assertEquals(1,result.tests());assertEquals(2,result.meaningfulImplementation());assertEquals(1,result.meaningfulTests());assertFalse(result.partial());
        assertTrue(result.indicators().containsAll(List.of("PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_TEST")));assertFalse(result.toString().contains("SECRET_FIXTURE"));
    }
    @Test void scaffoldArchiveCannotCountLauncherAsMeaningfulImplementation()throws Exception{
        Map<String,byte[]> files=new LinkedHashMap<>();
        files.put("sample/manage.py","def main():\n    from django.core.management import execute_from_command_line\n    execute_from_command_line([])".getBytes(StandardCharsets.UTF_8));
        files.put("sample/renamed/views.py","from django.shortcuts import render\ndef placeholder(request):\n    pass".getBytes(StandardCharsets.UTF_8));
        files.put("sample/renamed/urls.py","from django.urls import path\nurlpatterns = [path('fictional', placeholder)]".getBytes(StandardCharsets.UTF_8));
        files.put("sample/renamed/settings.py","SECRET_FIXTURE".getBytes(StandardCharsets.UTF_8));
        var result=PublicArchiveInspector.inspect(zip(files),expected(files),3,deadline());
        assertEquals(3,result.implementation());assertEquals(0,result.meaningfulImplementation());assertTrue(result.indicators().containsAll(List.of("PY_ENTRY","PY_DJANGO_URLS")));assertFalse(result.partial());
    }
    @Test void readmeEvidenceIsOptionalAndDoesNotReduceSourceCoverage()throws Exception{
        Map<String,byte[]> files=new LinkedHashMap<>();
        String sourcePath="sample/src/main/java/A.java",readmePath="sample/README.md";
        byte[] code="class A { public int add(int x) { return x+1; } }".getBytes(StandardCharsets.UTF_8);
        files.put(sourcePath,code);files.put(readmePath,"# Fictional project\nThis example processes fictional items to illustrate one workflow.\n## Setup\nRun the local build using fictional data.\nSECRET_FIXTURE".getBytes(StandardCharsets.UTF_8));
        var checked=PublicArchiveInspector.inspect(zip(files),expected(files),1,deadline());
        assertEquals(1,checked.implementation());assertEquals(1,checked.meaningfulImplementation());assertEquals("CHECKED",checked.readme().status());assertTrue(checked.readme().signals().contains("SETUP"));assertFalse(checked.toString().contains("SECRET_FIXTURE"));
        files.remove(readmePath);var absent=PublicArchiveInspector.inspect(zip(files),expected(files),1,deadline());assertEquals("NO_ROOT_README",absent.readme().status());assertEquals(1,absent.meaningfulImplementation());
        files.put(readmePath,new byte[PublicReadmeInspector.MAX_BYTES+1]);var large=PublicArchiveInspector.inspect(zip(files),expected(files),1,deadline());assertEquals("TOO_LARGE",large.readme().status());assertEquals(1,large.meaningfulImplementation());assertFalse(large.partial());
        files.put(readmePath,new byte[]{(byte)0xff});var unreadable=PublicArchiveInspector.inspect(zip(files),expected(files),1,deadline());assertEquals("UNREADABLE",unreadable.readme().status());assertEquals(1,unreadable.meaningfulImplementation());
    }
    @Test void readmeBlobMustStillMatchExactPinnedTreeHash()throws Exception{
        String path="sample/README.md";
        byte[] a="## Features\nFictional actual example".getBytes(StandardCharsets.UTF_8);
        byte[] mismatch=a.clone();mismatch[mismatch.length-1]^=1;
        assertThrows(IOException.class,()->PublicArchiveInspector.inspect(zip(Map.of(path,mismatch)),expected(Map.of(path,a)),0,deadline()));
    }

    @Test void missingExpectedTreeEntryMakesArchiveCoveragePartial()throws Exception{
        var files=new LinkedHashMap<String,byte[]>();
        files.put("sample/app/main.py","def convert(value):\n    return value + 1".getBytes(StandardCharsets.UTF_8));
        files.put("sample/README.md","Fictional documentation intentionally omitted from archive".getBytes(StandardCharsets.UTF_8));
        var expected=expected(files);files.remove("sample/README.md");
        var result=PublicArchiveInspector.inspect(zip(files),expected,1,deadline());
        assertTrue(result.partial());assertEquals("UNAVAILABLE",result.readme().status());
    }

    @Test void scopePartitionsRegularFilesAndCandidateSkipsWithoutPaths()throws Exception{
        var files=new LinkedHashMap<String,byte[]>();
        byte[] a="def compute(x):\n    return x + 1".getBytes(StandardCharsets.UTF_8);
        files.put("sample/app/a.py",a);
        files.put("sample/app/duplicate.py",a);
        files.put("sample/app/empty.py",new byte[0]);
        files.put("sample/app/large.py",new byte[PublicSourceInspector.MAX_BYTES+1]);
        files.put("sample/app/unreadable.py",new byte[]{(byte)0xff});
        files.put("sample/app/omitted.py","def omitted():\n    return 82".getBytes(StandardCharsets.UTF_8));
        files.put("sample/vendor/package.py",a);
        files.put("sample/app/credentials.py",a);
        files.put("sample/notes.txt",a);
        var expected=expected(files);
        files.remove("sample/app/omitted.py");
        var result=PublicArchiveInspector.inspect(zip(files),expected,6,deadline());
        var scope=result.scopeCoverage();
        assertEquals(new PublicRepositoryEvidenceService.ScopeCoverage(9,6,1,1,1,1,1,1,1,0,1,1),scope);
        assertEquals(1,result.implementation());assertTrue(result.partial());
        assertFalse(scope.toString().contains("omitted.py"));assertFalse(scope.toString().contains("compute"));
        assertEquals(new PublicRepositoryEvidenceService.ScopeCoverage(9,6,0,1,1,1,1,1,0,0,0,4),PublicArchiveInspector.unavailableCoverage(expected));
    }

    @Test void uniqueInspectionAttemptsAreBoundedAndCapIsDisjointFromDuplicates()throws Exception{
        var files=new LinkedHashMap<String,byte[]>();
        for(int i=0;i<PublicArchiveInspector.MAX_INSPECTED+1;i++){
            files.put("sample/app/module"+i+".py",("def value():\n    return "+i).getBytes(StandardCharsets.UTF_8));
        }
        files.put("sample/app/copy.py",files.get("sample/app/module0.py"));
        var result=PublicArchiveInspector.inspect(zip(files),expected(files),files.size(),deadline());
        assertEquals(new PublicRepositoryEvidenceService.ScopeCoverage(files.size(),files.size(),PublicArchiveInspector.MAX_INSPECTED,0,0,0,0,0,1,1,0,0),result.scopeCoverage());
        assertTrue(result.partial());
    }
}
