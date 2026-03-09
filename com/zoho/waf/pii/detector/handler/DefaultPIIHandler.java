package com.zoho.waf.pii.detector.handler;

import java.util.List;
import opennlp.tools.util.Span;

public class DefaultPIIHandler implements PIIHandler {
   @Override
   public String handleData(String data, List<Span> listOfSpan) {
      return data;
   }
}
