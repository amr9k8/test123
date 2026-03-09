package com.zoho.waf.pii.detector.zlab;

import com.zlabs.pii.PII;
import com.zlabs.pii.utils.PIIUtils;
import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.pii.detector.PIIDetectorImpl;
import com.zoho.waf.pii.detector.PIIScoreFilter;
import com.zoho.waf.pii.detector.handler.PIIHandler;
import com.zoho.waf.pii.util.PIIUtil;
import com.zoho.waf.util.WAFCommonUtil;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import opennlp.tools.util.Span;
import org.json.JSONObject;

public class ZLabPIIDetector extends PIIDetectorImpl {
   private static final Logger LOGGER = Logger.getLogger(ZLabPIIDetector.class.getName());

   public ZLabPIIDetector() {
      super(PIIConstants.DetectionType.ZLABPII);
   }

   public ZLabPIIDetector(List<PIIConstants.Category> category, List<PIIConstants.Sensitivity> sensitivityLevel, PIIHandler localPiiHandler) {
      super(category, sensitivityLevel, PIIConstants.DetectionType.ZLABPII, localPiiHandler);
   }

   public ZLabPIIDetector(PIIHandler handler) {
      super(PIIConstants.DetectionType.ZLABPII, handler);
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
   public JSONObject detect(String content, PIIScoreFilter filter, boolean enableDetailDetector) throws PIIException {
      JSONObject resultJson = new JSONObject();
      PIIConstants.ResultFormat infoFormat = this.getResultInfoFormat(enableDetailDetector);
      if (WAFCommonUtil.isValid(content) && filter != null) {
         List<Span> listOfSpan = new ArrayList<>();
         Set<String> piiMap = PIIUtils.piiMap.keySet();
         String[] tokenizedData = PIIUtil.tokenize(content);

         for (PIIType piiType : super.piiTypes) {
            String piiKey = piiType.getPIITypeName();
            if (piiMap.contains(piiKey)) {
               try {
                  Class<?> piiClass = Class.forName((String)PIIUtils.piiMap.get(piiKey));
                  Constructor<?> constructor = piiClass.getConstructor(String.class, String[].class, boolean.class);
                  Object instance = constructor.newInstance(content, tokenizedData, false);
                  List<PII> list = (List<PII>)piiClass.getMethod("findPII", null).invoke(instance, null);
                  int index = 0;

                  for (PII pii : list) {
                     String text = pii.getText();
                     int start = content.indexOf(text, index);
                     if (start != -1) {
                        int end = start + text.length();
                        index = end;
                        Span span = new Span(start, end, piiKey, pii.getScore());
                        if (infoFormat == PIIConstants.ResultFormat.DISABLE) {
                           this.updateResult(null, span, null, filter, listOfSpan);
                        } else {
                           JSONObject piiJson = PIIUtil.convertPiiDetectorResultAsJSON(
                              text, pii.getScore(), start, end, piiType, this.detectionType, infoFormat
                           );
                           this.updateResult(resultJson, span, piiJson, filter, listOfSpan);
                        }
                     }
                  }
               } catch (Exception var24) {
                  LOGGER.log(Level.SEVERE, "{0} Exception occured at zpii detector", var24.getMessage());
                  throw new PIIException(PIIException.PIIErrorCode.PII_DETECTION_FAILED, var24);
               }
            }
         }

         String regexBasedMaskedData = this.piiHandler.handlePII(content, listOfSpan);
         resultJson.put(PIIConstants.JsonKeys.MASKED_DATA.value(), regexBasedMaskedData);
      }

      return resultJson;
   }
}
