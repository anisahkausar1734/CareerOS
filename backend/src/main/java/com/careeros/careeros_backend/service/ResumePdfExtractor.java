package com.careeros.careeros_backend.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Single bounded extraction routine for explicit persistence and ephemeral preview.
 * Limits output, file size and page count, not every PDF parser internal allocation. */
final class ResumePdfExtractor {
    private ResumePdfExtractor(){}
    record Parsed(byte[] bytes,String text,int pageCount,int pagesWithUsableText,List<String> firstPageHeader,String fontFamily,Integer bodySize){
        @Override public String toString(){return "ParsedPrivatePdf[redacted]";}
    }
    private static final class TextLimitExceeded extends IOException {}
    private static final class ExtractionWriter extends Writer {
        private final StringBuilder text=new StringBuilder();
        @Override public void write(char[] chars,int offset,int length)throws IOException{
            if(length>ResumeService.MAX_EXTRACTED_CHARS-text.length())throw new TextLimitExceeded();
            text.append(chars,offset,length);
        }
        @Override public void flush(){}
        @Override public void close(){}
    }
    static Parsed parse(MultipartFile file,boolean captureHeader){
        if(file==null||file.isEmpty()||file.getSize()>ResumeService.MAX_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Upload one nonempty PDF (maximum 2 MB)");
        if(!"application/pdf".equalsIgnoreCase(file.getContentType()))throw invalid();
        try{return parseBytes(file.getBytes(),captureHeader,false);}catch(IOException|IllegalArgumentException ex){throw invalid();}
    }
    static Parsed editable(MultipartFile file){
        if(file==null||file.isEmpty()||file.getSize()>ResumeService.MAX_BYTES||!"application/pdf".equalsIgnoreCase(file.getContentType()))throw invalid();
        try{return parseBytes(file.getBytes(),false,true);}catch(IOException|IllegalArgumentException ex){throw invalid();}
    }
    static Parsed editable(byte[] stored){
        if(stored==null||stored.length>ResumeService.MAX_BYTES||stored.length<5)throw invalid();
        return parseBytes(stored.clone(),false,true);
    }
    private static Parsed parseBytes(byte[] bytes,boolean captureHeader,boolean captureStyle){
        boolean success=false;
        try{
            if(bytes.length>ResumeService.MAX_BYTES||bytes.length<5||!new String(bytes,0,5,StandardCharsets.US_ASCII).equals("%PDF-"))throw invalid();
            try(PDDocument document=Loader.loadPDF(bytes)){
                int pages=document.getNumberOfPages();
                if(document.isEncrypted()||pages<1||pages>10)throw invalid();
                var writer=new ExtractionWriter();int[] usable={0};
                List<String> header=new ArrayList<>();
                Map<String,Integer> fonts=new HashMap<>();Map<Integer,Integer> sizes=new HashMap<>();int[] sample={0};
                var stripper=new PDFTextStripper(){
                    @Override protected void processTextPosition(TextPosition position){
                        if(captureStyle&&sample[0]<12000&&position.getUnicode()!=null&&!position.getUnicode().isBlank()){
                            sample[0]++;
                            String raw=position.getFont()==null?"":Objects.toString(position.getFont().getName(),"").toLowerCase(Locale.ROOT);
                            String family=raw.matches(".*(courier|mono|consolas).*")?"MONO":raw.matches(".*(times|serif|georgia|garamond).*")&&!raw.contains("sans")?"SERIF":raw.matches(".*(helvetica|arial|calibri|sans|verdana|tahoma|roboto).*")?"SANS":"UNKNOWN";
                            fonts.merge(family,1,Integer::sum);
                            int size=Math.round(position.getFontSizeInPt());if(size>=8&&size<=14)sizes.merge(size,1,Integer::sum);
                        }
                        super.processTextPosition(position);
                    }
                    private int start;
                    @Override protected void startPage(PDPage page)throws IOException{start=writer.text.length();super.startPage(page);}
                    @Override protected void endPage(PDPage page)throws IOException{
                        super.endPage(page);
                        String pageText=writer.text.substring(start);
                        if(ResumeService.usableText(pageText))usable[0]++;
                        if(captureHeader&&getCurrentPageNo()==1)
                            pageText.lines().map(String::strip).filter(l->!l.isEmpty()).limit(3).forEach(l->header.add(l.length()<=150?l:""));
                    }
                };
                stripper.setStartPage(1);stripper.setEndPage(pages);stripper.writeText(document,writer);
                String family=fonts.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).findFirst().orElse("UNKNOWN");
                Integer size=sizes.entrySet().stream().sorted(Map.Entry.<Integer,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).findFirst().orElse(null);
                if(size!=null)size=Math.max(10,Math.min(13,size));
                var result=new Parsed(bytes,writer.text.toString(),pages,usable[0],List.copyOf(header),family,size);
                success=true;return result;
            }
        }catch(TextLimitExceeded ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Resume has too much extracted text");}
        catch(IOException|IllegalArgumentException ex){throw invalid();}
        finally{if(!success&&bytes!=null)Arrays.fill(bytes,(byte)0);}
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Upload a readable, unencrypted PDF of up to 10 pages");}
}
