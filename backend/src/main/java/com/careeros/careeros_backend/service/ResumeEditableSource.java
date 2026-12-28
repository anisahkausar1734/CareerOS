package com.careeros.careeros_backend.service;

import java.time.LocalDateTime;
import java.util.Arrays;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** A temporary, explicitly requested editable copy. No repository writes,
 * raw logging, extracted text persistence, or external document processing. */
public final class ResumeEditableSource {
    private ResumeEditableSource(){}
    public record Result(String status,String text,String fontFamily,Integer bodySize,int pages,int readablePages){
        @Override public String toString(){return "EditableResume[redacted]";}
    }
    public static Result upload(MultipartFile file){return result(ResumePdfExtractor.editable(file));}
    static Result stored(byte[] bytes,LocalDateTime revision,String expected){
        if(expected==null||expected.length()>50||revision==null)throw changed();
        try{if(!revision.equals(LocalDateTime.parse(expected)))throw changed();}
        catch(java.time.format.DateTimeParseException ex){throw changed();}
        return result(ResumePdfExtractor.editable(bytes));
    }
    private static ResponseStatusException changed(){return new ResponseStatusException(HttpStatus.CONFLICT,"Selected Resume changed; refresh its source.");}
    private static Result result(ResumePdfExtractor.Parsed pdf){
        try{
            String text=pdf.text().replace("\r\n","\n").replace('\r','\n').replace("\t","    ").strip();
            String status=pdf.pagesWithUsableText()==0||text.isBlank()?"UNREADABLE":
                text.length()>12000?"TOO_LONG":
                text.codePoints().anyMatch(c->c!='\n'&&(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.SURROGATE||c==0xFFFD))?"UNSUPPORTED_TEXT":
                pdf.pagesWithUsableText()<pdf.pageCount()?"PARTIAL":"READY";
            return new Result(status,("READY".equals(status)||"PARTIAL".equals(status))?text:"",pdf.fontFamily(),pdf.bodySize(),pdf.pageCount(),pdf.pagesWithUsableText());
        }finally{Arrays.fill(pdf.bytes(),(byte)0);}
    }
}
