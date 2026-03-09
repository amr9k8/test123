package com.adventnet.iam.security;

import java.util.regex.Pattern;
import org.w3c.dom.Element;

public class RegexRule {
   private String name;
   private Pattern pattern;
   private int timeOutInMillis;
   private int iterationCount;

   public RegexRule(Element element) {
      this.name = element.getAttribute("name");
      this.pattern = Pattern.compile(element.getAttribute("value"));
      this.timeOutInMillis = this.getIntegerValue(element.getAttribute("timeout"));
      this.iterationCount = this.getIntegerValue(element.getAttribute("iteration"));
   }

   public RegexRule(String name, String value) {
      this.name = name;
      this.pattern = Pattern.compile(value);
   }

   public RegexRule(String name, String value, int timeout, int maxIterationCount) {
      this.name = name;
      this.pattern = Pattern.compile(value);
      this.timeOutInMillis = timeout;
      this.iterationCount = maxIterationCount;
   }

   public String getName() {
      return this.name;
   }

   public String getValue() {
      return this.pattern.toString();
   }

   public Pattern getPattern() {
      return this.pattern;
   }

   public int getIterationCount() {
      return this.iterationCount;
   }

   public int getTimeOut() {
      return this.timeOutInMillis;
   }

   public void setTimeOut(int timeout) {
      this.timeOutInMillis = timeout;
   }

   private int getIntegerValue(String value) {
      return SecurityUtil.isValid(value) ? Integer.parseInt(value) : -1;
   }
}
