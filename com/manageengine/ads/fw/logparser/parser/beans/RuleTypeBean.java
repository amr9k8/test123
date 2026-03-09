package com.manageengine.ads.fw.logparser.parser.beans;

import com.google.common.base.Strings;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RuleTypeBean {
   private final Long ruleId;
   private final RuleTypeBean.PARSER_TYPE parserType;
   private Pattern pattern = null;
   private Matcher matcher = null;
   private String keySeparator = null;
   private String valueSeparator = null;
   private ArrayList<ParserRuleBean> parserRules = null;

   public RuleTypeBean(Long ruleId, RuleTypeBean.PARSER_TYPE parserType) {
      this.ruleId = ruleId;
      this.parserType = parserType;
   }

   public void setPattern(Pattern pattern) throws Exception {
      if (pattern == null) {
         throw new Exception("Null Pattern");
      } else {
         this.pattern = pattern;
         this.matcher = pattern.matcher("");
      }
   }

   public Long getRuleId() {
      return this.ruleId;
   }

   public Pattern getPattern() {
      return this.pattern;
   }

   public RuleTypeBean.PARSER_TYPE getParserType() {
      return this.parserType;
   }

   public Matcher getMatcher() {
      return this.matcher;
   }

   public ArrayList<ParserRuleBean> getParserRules() {
      return this.parserRules;
   }

   public void setParserRules(ArrayList<ParserRuleBean> parserRules) {
      this.parserRules = parserRules;
   }

   public String getKeySeparator() {
      return this.keySeparator;
   }

   public void setKeySeparator(String keySeparator) {
      if (Strings.isNullOrEmpty(keySeparator)) {
         this.keySeparator = null;
      } else {
         try {
            this.keySeparator = URLDecoder.decode(keySeparator, "UTF8");
         } catch (UnsupportedEncodingException var3) {
            this.keySeparator = keySeparator;
            var3.printStackTrace();
         }
      }
   }

   public String getValueSeparator() {
      return this.valueSeparator;
   }

   public void setValueSeparator(String valueSeparator) {
      this.valueSeparator = valueSeparator;
   }

   public static enum PARSER_TYPE {
      REGEX,
      LOGFORMAT,
      SEPARATOR;

      public static RuleTypeBean.PARSER_TYPE getParserType(String type) {
         if (type.equals("REGEX")) {
            return REGEX;
         } else if (type.equals("LOGFORMAT")) {
            return LOGFORMAT;
         } else {
            return type.equals("SEPARATOR") ? SEPARATOR : REGEX;
         }
      }
   }
}
