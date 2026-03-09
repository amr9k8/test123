package com.zoho.waf.pii.detector.handler;

import java.util.List;
import opennlp.tools.util.Span;

public class MaskHandler implements PIIHandler {
   private static final String DEFAULT_MASK_STRING = "*****";
   private String maskString;

   public MaskHandler() {
      this("*****");
   }

   public MaskHandler(String maskString) {
      this.maskString = maskString;
   }

   @Override
   public String handleData(String data, List<Span> listOfSpan) {
      StringBuilder sb = new StringBuilder(data);
      int bias = 0;
      int start = 0;
      int end = 0;
      int maskLength = this.maskString.length();

      for (Span span : listOfSpan) {
         start = span.getStart();
         end = span.getEnd();
         sb.replace(start + bias, end + bias, this.maskString);
         bias += maskLength - (end - start);
      }

      return sb.toString();
   }
}
