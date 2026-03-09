package com.zoho.waf.pii.detector;

import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.JSONDataFormat;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public interface PIIDetector {
   JSONObject detect(String var1) throws PIIException;

   JSONObject detect(String var1, boolean var2) throws PIIException;

   JSONObject detect(String var1, PIIScoreFilter var2) throws PIIException;

   JSONObject detect(String var1, PIIScoreFilter var2, boolean var3) throws PIIException;

   default Set<PIIType> detectPIITypes(String[] data) throws PIIException {
      Set<PIIType> piiTypes = null;
      JSONObject result = this.detect((String)StringUtil.joinToString(Arrays.asList(data)), true);
      JSONArray piiTypeArray = result.optJSONArray(PIIConstants.JsonKeys.DETECTED_PII.value());
      if (piiTypeArray != null) {
         piiTypes = new HashSet<>();

         for (int i = 0; i < piiTypeArray.length(); i++) {
            DataFormat piiTypeData = new JSONDataFormat((JSONObject)piiTypeArray.get(i));
            piiTypes.add(
               new PIIType(
                  piiTypeData, PIIConstants.Category.valueOf(StringUtil.toUpperCase(piiTypeData.getString(PIIConstants.JsonKeys.PII_CATEGORY.value())))
               )
            );
         }
      }

      return piiTypes;
   }
}
