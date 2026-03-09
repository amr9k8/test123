package com.zoho.waf.pii.detector;

import com.zlabs.pii.utils.NLPUtils;
import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.pii.detector.handler.DefaultPIIHandler;
import com.zoho.waf.pii.detector.handler.Indexer;
import com.zoho.waf.pii.detector.handler.PIIHandler;
import com.zoho.waf.pii.util.PIIUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import opennlp.tools.util.Span;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class PIIDetectorImpl implements PIIDetector {
   public static final List<PIIConstants.Category> DEFAULT_CATEGORY = Arrays.asList(
      PIIConstants.Category.PERSONAL,
      PIIConstants.Category.IDENTITY,
      PIIConstants.Category.AUTHENTICATION_AND_AUTHORIZATION,
      PIIConstants.Category.FINANCIAL,
      PIIConstants.Category.ACCOUNT,
      PIIConstants.Category.ZOHOPII,
      PIIConstants.Category.DEVICE_INFORMATION,
      PIIConstants.Category.INTERNET_AND_TELECOMMUNICATION
   );
   public static final List<PIIConstants.Sensitivity> DEFAULT_SENSITIVITY = Arrays.asList(PIIConstants.Sensitivity.HIGH, PIIConstants.Sensitivity.MEDIUM);
   protected List<PIIType> piiTypes;
   protected PIIHandler piiHandler;
   protected PIIConstants.DetectionType detectionType;

   public PIIDetectorImpl(
      List<PIIConstants.Category> category, List<PIIConstants.Sensitivity> sensitivity, PIIConstants.DetectionType detectionType, PIIHandler localPiiHandler
   ) {
      this.initPIITypes(category, sensitivity, detectionType);
      this.piiHandler = localPiiHandler;
      this.detectionType = detectionType;
   }

   public PIIDetectorImpl(PIIConstants.DetectionType detectionType) {
      this(DEFAULT_CATEGORY, DEFAULT_SENSITIVITY, detectionType, new DefaultPIIHandler());
   }

   public PIIDetectorImpl(PIIConstants.DetectionType detectionType, PIIHandler handler) {
      this(DEFAULT_CATEGORY, DEFAULT_SENSITIVITY, detectionType, handler);
   }

   private void initPIITypes(List<PIIConstants.Category> category, List<PIIConstants.Sensitivity> sensitivity, PIIConstants.DetectionType detectionType) {
      this.piiTypes = new ArrayList<>();
      Map<String, List<PIIType>> piiInfoLookUpMap = PIIDetectorFactory.getPiiInfoList();

      for (PIIConstants.Category cat : category) {
         for (PIIConstants.Sensitivity sens : sensitivity) {
            String uniqueKey = PIIUtil.createUniqueKeyFromStrings(cat.toString(), sens.toString(), detectionType.toString());
            if (piiInfoLookUpMap.get(uniqueKey) != null) {
               this.piiTypes.addAll(piiInfoLookUpMap.get(uniqueKey));
            }
         }
      }
   }

   protected void updateResult(JSONObject resultJson, Span span, JSONObject piiJson, PIIScoreFilter filter, List<Span> listOfSpan) {
      Float detectedPIIscore = piiJson != null
         ? piiJson.getFloat(PIIConstants.JsonKeys.CONFIDENCE_LEVEL.value())
         : Float.parseFloat(NLPUtils.decimalFormat.format(span.getProb()));
      if (filter.isValidScore(detectedPIIscore)) {
         listOfSpan.add(span);
         if (resultJson != null) {
            if (resultJson.has(PIIConstants.JsonKeys.DETECTED_PII.value())) {
               resultJson.accumulate(PIIConstants.JsonKeys.DETECTED_PII.value(), piiJson);
            } else {
               JSONArray array = new JSONArray();
               array.put(piiJson);
               resultJson.put(PIIConstants.JsonKeys.DETECTED_PII.value(), array);
            }
         }
      }
   }

   public List<PIIType> getPIITypes() {
      return this.piiTypes;
   }

   public PIIConstants.ResultFormat getResultInfoFormat(boolean enableDetailDetector) {
      if (enableDetailDetector) {
         return this.piiHandler instanceof Indexer ? PIIConstants.ResultFormat.INDEX : PIIConstants.ResultFormat.NORMAL;
      } else {
         return PIIConstants.ResultFormat.DISABLE;
      }
   }
}
