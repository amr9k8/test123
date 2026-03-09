package com.zoho.waf.pii.detector;

import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.util.PIIUtil;
import java.util.List;
import org.json.JSONObject;

public class CombinedPIIDetector implements PIIDetector {
   List<PIIDetectorImpl> piiDetectors;

   public CombinedPIIDetector(List<PIIDetectorImpl> piiDetectors) {
      this.piiDetectors = piiDetectors;
   }

   @Override
   public JSONObject detect(String data) throws PIIException {
      return this.detect(data, false);
   }

   @Override
   public JSONObject detect(String data, boolean enableDetailDetector) throws PIIException {
      return this.detect(data, new PIIScoreFilter(0.8F), enableDetailDetector);
   }

   @Override
   public JSONObject detect(String data, PIIScoreFilter filter) throws PIIException {
      return this.detect(data, filter, false);
   }

   @Override
   public JSONObject detect(String data, PIIScoreFilter filter, boolean enableDetailDetector) throws PIIException {
      JSONObject combinedResult = new JSONObject();

      for (PIIDetectorImpl piiDetector : this.piiDetectors) {
         JSONObject resultJSON = piiDetector.detect(data, filter, enableDetailDetector);
         data = resultJSON.optString(PIIConstants.JsonKeys.MASKED_DATA.value());
         combinedResult.put(PIIConstants.JsonKeys.MASKED_DATA.value(), data);
         if (enableDetailDetector) {
            PIIUtil.combineDetectedPIIs(resultJSON.optJSONArray(PIIConstants.JsonKeys.DETECTED_PII.value()), combinedResult);
         }
      }

      return combinedResult;
   }
}
