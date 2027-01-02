package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.ApplicationRequest;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.mongodb.core.query.Update;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

class OpportunityManualInputQualityTest {
    @Test void suspiciousCustomLabelsNeedAcknowledgmentWithoutPretendingTruth(){
        for(String value:new String[]{"Softjhgvgh","hcgvhbkj","nbvgfcv"}){
            assertThrows(ResponseStatusException.class,()->OpportunityManualInputQuality.label(value,"Role",true,false));
            assertEquals(value,OpportunityManualInputQuality.label(value,"Role",true,true));
        }
        for(String real:new String[]{"TCS","SQL Engineer","3M","新しい研究所","Zürich","R&D Lead","České Budějovice"})
            assertEquals(real,OpportunityManualInputQuality.label(real,"Location",true,false));
        assertThrows(ResponseStatusException.class,()->OpportunityManualInputQuality.label("wrong\u202e","Company",true,true));
    }
    @Test void noisyRequirementsRejectedInLifecycleWritesAndValidSourcesPreserved(){
        for(String value:new String[]{"gfcvbn","Required skills:\ngfcvbn","!!!","hhhhhhhh","nbvgfcv hcgvhbkj"}){
            assertThrows(ResponseStatusException.class,()->OpportunityManualInputQuality.requirements(value));
            var request=new ApplicationRequest();request.setRequirements(value);
            assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.applyLifecycle(request,new Update()));
        }
        for(String value:new String[]{"Java","C++","SQL","Python or Java","Graduation year: 2028","Minimum CGPA 8/10","研究経験が必要です","Experience with specialized cryogenic equipment"})
            assertEquals(value,OpportunityManualInputQuality.requirements(value));
        assertNull(OpportunityManualInputQuality.requirements(""));
    }
    @Test void newConfirmationFlagStrictBooleanAndNoLifecycleMutation(){
        var mapper=new ObjectMapper();
        assertDoesNotThrow(()->ApplicationRequest.validateJsonShape(mapper.readTree("{\"manualMetadataConfirmed\":true}")));
        assertThrows(ResponseStatusException.class,()->ApplicationRequest.validateJsonShape(mapper.readTree("{\"manualMetadataConfirmed\":\"true\"}")));
        var request=new ApplicationRequest();request.setManualMetadataConfirmed(true);
        assertFalse(request.hasLifecycleFields());
    }
}
