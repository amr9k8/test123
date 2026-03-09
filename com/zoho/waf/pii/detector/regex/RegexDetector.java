package com.zoho.waf.pii.detector.regex;

import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.pii.detector.PIIDetectorFactory;
import com.zoho.waf.pii.detector.PIIDetectorImpl;
import com.zoho.waf.pii.detector.PIIScoreFilter;
import com.zoho.waf.pii.detector.handler.PIIHandler;
import com.zoho.waf.pii.util.PIIUtil;
import com.zoho.waf.util.WAFCommonUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import opennlp.tools.namefind.RegexNameFinder;
import opennlp.tools.util.Span;
import org.json.JSONObject;

public class RegexDetector extends PIIDetectorImpl {
   public RegexDetector() {
      super(PIIConstants.DetectionType.REGEX);
   }

   public RegexDetector(PIIHandler handler) {
      super(PIIConstants.DetectionType.REGEX, handler);
   }

   public RegexDetector(List<PIIConstants.Category> category, List<PIIConstants.Sensitivity> sensitivity, PIIHandler piiHandler) {
      super(category, sensitivity, PIIConstants.DetectionType.REGEX, piiHandler);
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
   public JSONObject detect(String data, PIIScoreFilter filter) {
      return this.detect(data, filter, false);
   }

   @Override
   public JSONObject detect(String data, PIIScoreFilter filter, boolean enableDetailDetector) {
      JSONObject resultJson = new JSONObject();
      PIIConstants.ResultFormat resultFormat = this.getResultInfoFormat(enableDetailDetector);
      if (WAFCommonUtil.isValid(data) && filter != null) {
         List<Span> listOfSpan = new ArrayList<>();

         for (PIIType piiType : super.piiTypes) {
            String key = piiType.getPIITypeName();
            Span[] spans = this.findPII(data, key);

            for (int i = 0; i < spans.length; i++) {
               if (resultFormat == PIIConstants.ResultFormat.DISABLE) {
                  this.updateResult(null, spans[i], null, filter, listOfSpan);
               } else {
                  JSONObject piiJson = PIIUtil.convertPiiDetectorResultAsJSON(
                     data.substring(spans[i].getStart(), spans[i].getEnd()),
                     (float)spans[i].getProb(),
                     spans[i].getStart(),
                     spans[i].getEnd(),
                     piiType,
                     PIIConstants.DetectionType.REGEX,
                     resultFormat
                  );
                  this.updateResult(resultJson, spans[i], piiJson, filter, listOfSpan);
               }
            }
         }

         String regexBasedMaskedData = this.piiHandler.handlePII(data, listOfSpan);
         resultJson.put(PIIConstants.JsonKeys.MASKED_DATA.value(), regexBasedMaskedData);
      }

      return resultJson;
   }

   private Span[] findPII(String content, String key) {
      PIIRegexType regex = PIIDetectorFactory.getPiiRegexList().get(key);
      RegexNameFinder finder = new RegexNameFinder(new Pattern[]{regex.getPattern()}, key);
      Span[] spans = finder.find(content);

      for (int i = 0; i < spans.length; i++) {
         float score = regex.getScore();
         int start = spans[i].getStart();
         int end = spans[i].getEnd();
         int substringLength = end - start;
         if (this.isSubstringLengthValid(substringLength, regex)) {
            score += 0.2F;
         }

         if (this.isSubstringValid(content, start, end)) {
            score += 0.2F;
         }

         spans[i] = new Span(start, end, key, score);
      }

      return spans;
   }

   private boolean isSubstringLengthValid(int substringLength, PIIRegexType regex) {
      int minLength = regex.getMinimumLength();
      int maxLength = regex.getMaximumLength();
      return substringLength >= minLength && substringLength <= maxLength;
   }

   private boolean isSubstringValid(String content, int start, int end) {
      boolean validSubstring = false;
      if (start == 0 || Character.isWhitespace(content.charAt(start - 1))) {
         if (end < content.length()) {
            validSubstring = Character.isWhitespace(content.charAt(end));
         } else {
            validSubstring = true;
         }
      }

      return validSubstring && !content.substring(start, end).contains(" ");
   }
}
