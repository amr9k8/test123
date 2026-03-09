package com.zoho.waf.pii.util;

import com.zlabs.pii.models.ZTokenizerModel;
import com.zlabs.pii.utils.NLPUtils;
import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.pii.detector.PIIDetectorFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import opennlp.tools.tokenize.TokenizerME;
import org.json.JSONArray;
import org.json.JSONObject;

public final class PIIUtil {
   private static final Logger LOGGER = Logger.getLogger(PIIUtil.class.getName());

   public static String[] tokenize(String data) {
      try {
         TokenizerME tokenizer = new TokenizerME(ZTokenizerModel.getInstance(PIIDetectorFactory.isRegexResourceOnly()).getTokenizerModel());
         return tokenizer.tokenize(data);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Failed Tokenizing data", var3.getMessage());
         return null;
      }
   }

   public static String createUniqueKeyFromStrings(String... varags) {
      StringBuilder sb = new StringBuilder("");

      for (int i = 0; i < varags.length; i++) {
         sb.append(varags[i]);
         if (i != varags.length - 1) {
            sb.append(":");
         }
      }

      return sb.toString();
   }

   public static JSONObject convertPiiDetectorResultAsJSON(
      String piiData,
      float confidenceLevel,
      int startIndex,
      int endIndex,
      PIIType piiType,
      PIIConstants.DetectionType detectionType,
      PIIConstants.ResultFormat resultFormat
   ) {
      JSONObject piiJson = new JSONObject();
      piiJson.put(PIIConstants.JsonKeys.PII_DATA.value(), piiData);
      piiJson.put(PIIConstants.JsonKeys.CONFIDENCE_LEVEL.value(), NLPUtils.decimalFormat.format(confidenceLevel));
      if (resultFormat == PIIConstants.ResultFormat.INDEX) {
         piiJson.put(PIIConstants.JsonKeys.START_INDEX.value(), startIndex);
         piiJson.put(PIIConstants.JsonKeys.END_INDEX.value(), endIndex);
      }

      piiJson.put(PIIConstants.JsonKeys.PII_CATEGORY.value(), piiType.getCategory().value());
      piiJson.put(PIIConstants.JsonKeys.SENSITIVITY_LEVEL.value(), piiType.getSensitivityLevel().name());
      piiJson.put(PIIConstants.JsonKeys.NAME.value(), piiType.getPIITypeName());
      piiJson.put(PIIConstants.JsonKeys.DETECTION_TYPE.value(), detectionType.toString());
      return piiJson;
   }

   public static void combineDetectedPIIs(JSONArray detectedPIIs, JSONObject resultJSON) {
      if (detectedPIIs != null) {
         if (resultJSON.has(PIIConstants.JsonKeys.DETECTED_PII.value())) {
            for (int i = 0; i < detectedPIIs.length(); i++) {
               resultJSON.accumulate(PIIConstants.JsonKeys.DETECTED_PII.value(), detectedPIIs.get(i));
            }
         } else {
            resultJSON.put(PIIConstants.JsonKeys.DETECTED_PII.value(), detectedPIIs);
         }
      }
   }
}
