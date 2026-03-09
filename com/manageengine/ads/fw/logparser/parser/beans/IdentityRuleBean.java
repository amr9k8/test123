package com.manageengine.ads.fw.logparser.parser.beans;

import java.util.regex.Pattern;

public class IdentityRuleBean {
   private Long ruleId = null;
   private Long formatId = null;
   private Pattern pattern = null;
   private String subRegex = null;
   private Boolean isPrimary = true;
   private Long checkLines = 5L;

   public IdentityRuleBean(Long ruleId) {
      this.ruleId = ruleId;
   }

   public Long getFormatId() {
      return this.formatId;
   }

   public void setFormatId(Long formatId) {
      this.formatId = formatId;
   }

   public Long getRuleId() {
      return this.ruleId;
   }

   public void setRuleId(Long ruleId) {
      this.ruleId = ruleId;
   }

   public Pattern getPattern() {
      return this.pattern;
   }

   public void setPattern(String regex) {
      this.pattern = Pattern.compile(regex);
   }

   public void setPattern(Pattern pattern) {
      this.pattern = pattern;
   }

   public String getSubRegex() {
      return this.subRegex;
   }

   public void setSubRegex(String subRegex) {
      this.subRegex = subRegex;
   }

   public Boolean isPrimary() {
      return this.isPrimary;
   }

   public void setIsPrimary(Boolean primary) {
      this.isPrimary = primary;
   }

   public Long getCheckLines() {
      return this.checkLines;
   }

   public void setCheckLines(Long checkLines) {
      this.checkLines = checkLines;
   }
}
