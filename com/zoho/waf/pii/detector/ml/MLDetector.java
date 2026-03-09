package com.zoho.waf.pii.detector.ml;

import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.pii.detector.PIIDetectorImpl;
import com.zoho.waf.pii.detector.PIIScoreFilter;
import com.zoho.waf.pii.detector.handler.PIIHandler;
import com.zoho.waf.pii.util.PIIUtil;
import com.zoho.waf.util.WAFCommonUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import opennlp.tools.util.Span;
import org.json.JSONArray;
import org.json.JSONObject;

public class MLDetector extends PIIDetectorImpl {
   public MLDetector() {
      super(PIIConstants.DetectionType.MACHINE_LEARNING);
   }

   public MLDetector(PIIHandler localPiiHandler) {
      super(PIIConstants.DetectionType.MACHINE_LEARNING, localPiiHandler);
   }

   public MLDetector(List<PIIConstants.Category> category, List<PIIConstants.Sensitivity> sensitivityLevel, PIIHandler piiHandler) {
      super(category, sensitivityLevel, PIIConstants.DetectionType.MACHINE_LEARNING, piiHandler);
   }

   private List<Span> spanToList(Span[] spans, String[] data, PIIType piiType, String content, JSONArray array, PIIConstants.ResultFormat resultFormat) {
      List<Span> listOfSpan = Collections.synchronizedList(new ArrayList<>());
      String[] spanAsStrings = Span.spansToStrings(spans, data);
      int endIndex = 0;

      for (int i = 0; i < spanAsStrings.length; i++) {
         int startIndex = content.indexOf(spanAsStrings[i], endIndex);
         if (startIndex != -1) {
            endIndex = startIndex + spanAsStrings[i].length();
            if (resultFormat != PIIConstants.ResultFormat.DISABLE) {
               JSONObject piiJson = PIIUtil.convertPiiDetectorResultAsJSON(
                  spanAsStrings[i], (float)spans[i].getProb(), startIndex, endIndex, piiType, PIIConstants.DetectionType.MACHINE_LEARNING, resultFormat
               );
               array.put(piiJson);
            }

            listOfSpan.add(new Span(startIndex, endIndex));
         }
      }

      return listOfSpan;
   }

   @Override
   public JSONObject detect(String data, boolean enableDetailDetector) throws PIIException {
      JSONObject resultJson = new JSONObject();
      List<Span> listOfSpan = Collections.synchronizedList(new ArrayList<>());
      JSONArray detectedPIIs = new JSONArray();
      PIIConstants.ResultFormat infoFormat = this.getResultInfoFormat(enableDetailDetector);
      if (WAFCommonUtil.isValid(data)) {
         for (PIIType modelName : super.piiTypes) {
            Span[] detectedPII = NameFinderMLModel.getInstance(false).findPII(data, modelName.getPIITypeName());
            listOfSpan.addAll(this.spanToList(detectedPII, PIIUtil.tokenize(data), modelName, data, detectedPIIs, infoFormat));
         }

         if (enableDetailDetector) {
            PIIUtil.combineDetectedPIIs(detectedPIIs, resultJson);
         }

         String mlBasedMaskedData = this.piiHandler.handlePII(data, listOfSpan);
         resultJson.put(PIIConstants.JsonKeys.MASKED_DATA.value(), mlBasedMaskedData);
      }

      return resultJson;
   }

   @Override
   public JSONObject detect(String data) throws PIIException {
      return this.detect(data, false);
   }

   @Override
   public JSONObject detect(String data, PIIScoreFilter filter) throws PIIException {
      return this.detect(data);
   }

   @Override
   public JSONObject detect(String data, PIIScoreFilter filter, boolean enableDetailDetector) throws PIIException {
      return this.detect(data, enableDetailDetector);
   }
}
