package com.careeros.careeros_backend.service;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.pdfbox.pdmodel.encryption.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class ResumeEditableSourceTest {
    private byte[] pdf(Standard14Fonts.FontName font,int count,boolean encrypted,String... lines)throws Exception{
        try(var doc=new PDDocument();var out=new ByteArrayOutputStream()){
            for(int i=0;i<count;i++){var page=new PDPage();doc.addPage(page);if(i!=0)continue;
                try(var stream=new PDPageContentStream(doc,page)){stream.beginText();stream.setFont(new PDType1Font(font),12);stream.setLeading(16);stream.newLineAtOffset(50,700);for(String line:lines){stream.showText(line);stream.newLine();}stream.endText();}
            }
            if(encrypted){doc.protect(new StandardProtectionPolicy("owner","secret",new AccessPermission()));}
            doc.save(out);return out.toByteArray();
        }
    }
    private ResumeEditableSource.Result run(byte[] b){return ResumeEditableSource.upload(new MockMultipartFile("file","fixture.pdf","application/pdf",b));}
    @Test void realPdfExtractionFontAndRevisionBoundCopies()throws Exception{
        var bytes=pdf(Standard14Fonts.FontName.TIMES_ROMAN,1,false,"Fictional Student","Education","Projects","Implemented SQL filters");
        var retained=bytes.clone();var result=run(bytes.clone());
        assertEquals("READY",result.status());assertTrue(result.text().contains("Implemented SQL filters"));assertEquals("SERIF",result.fontFamily());assertEquals(12,result.bodySize());
        var revision=LocalDateTime.of(2026,12,25,12,0);
        assertEquals(result.text(),ResumeEditableSource.stored(bytes,revision,revision.toString()).text());assertArrayEquals(retained,bytes);
        assertThrows(ResponseStatusException.class,()->ResumeEditableSource.stored(bytes,revision,"2026-12-26T12:00:00"));
        assertEquals("SANS",run(pdf(Standard14Fonts.FontName.HELVETICA,1,false,"Synthetic text")).fontFamily());
    }
    @Test void unreadablePartialMalformedEncryptedOversizedAndTooLong()throws Exception{
        assertEquals("UNREADABLE",run(pdf(Standard14Fonts.FontName.HELVETICA,1,false)).status());
        var partial=run(pdf(Standard14Fonts.FontName.COURIER,2,false,"Fictional Text"));assertEquals("PARTIAL",partial.status());assertEquals(1,partial.readablePages());assertEquals("MONO",partial.fontFamily());
        assertThrows(ResponseStatusException.class,()->run("%PDF-invalid".getBytes()));
        assertThrows(ResponseStatusException.class,()->run(pdf(Standard14Fonts.FontName.HELVETICA,11,false,"Synthetic")));
        assertThrows(ResponseStatusException.class,()->run(pdf(Standard14Fonts.FontName.HELVETICA,1,true,"Synthetic")));
        assertThrows(ResponseStatusException.class,()->run(new byte[2*1024*1024+1]));
        var lines=new String[301];Arrays.fill(lines,"Fictional evidence for testing only - no real Resume details.");
        var longResult=run(pdf(Standard14Fonts.FontName.HELVETICA,1,false,lines));assertEquals("TOO_LONG",longResult.status());assertEquals("",longResult.text());
    }
}
