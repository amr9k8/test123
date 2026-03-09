package com.manageengine.ads.fw.logparser.parser.extractors;

import com.google.common.base.Strings;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.logparser.constants.LogParserConstants;
import com.manageengine.ads.fw.logparser.parser.actions.ApplyWhenAction;
import com.manageengine.ads.fw.logparser.parser.actions.ParserRuleAction;
import com.manageengine.ads.fw.logparser.parser.beans.AttributeBean;
import com.manageengine.ads.fw.logparser.parser.beans.ParserRuleBean;
import com.manageengine.ads.fw.logparser.parser.beans.RuleTypeBean;
import com.manageengine.ads.fw.logparser.regex.NamedMatcher;
import com.manageengine.ads.fw.logparser.regex.NamedPattern;
import com.manageengine.ads.fw.logparser.util.ParserFormatUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.math.NumberUtils;

public class LogFieldExtractor extends BaseFieldExtractor {
   private static final Logger LOGGER = Logger.getLogger(LogFieldExtractor.class.getName());
   private static final Pattern SUB_PATTERN = Pattern.compile("_\\((.*?)\\)");
   private Matcher subMatcher = SUB_PATTERN.matcher("");
   private List<String> dynamicFields = null;
   private String keySeparator = null;
   private final SimpleDateFormat hourDf = new SimpleDateFormat("yyyy-MM-dd HH:00:00");
   private final ArrayList<ParserRuleBean> primaryParserRules;
   private final ArrayList<ParserRuleBean> skipParserRules;
   private final ArrayList<ParserRuleBean> nonSkipParserRules;
   private final HashMap<String, Object> fields = new HashMap<>();
   private ArrayList<String> dateFormatSet = new ArrayList<>();
   private NamedMatcher namedDatePrefixMatcher = null;

   public LogFieldExtractor(Long formatId) throws Exception {
      super(formatId);
      ParserRuleAction importParserRuleSet = new ParserRuleAction(formatId);
      this.primaryParserRules = importParserRuleSet.getPrimaryParserRuleList();
      this.skipParserRules = importParserRuleSet.getSkipParserRuleList();
      this.nonSkipParserRules = importParserRuleSet.getNonSkipParserRuleList();
      String prefixDatePattern = ParserFormatUtil.getFormatLogPrefix(formatId);
      if (!Strings.isNullOrEmpty(prefixDatePattern) && prefixDatePattern.contains("<")) {
         NamedPattern namedPatternDatePrefix = NamedPattern.compile(prefixDatePattern);
         this.namedDatePrefixMatcher = namedPatternDatePrefix.matcher("");
      }
   }

   private String getDerivedValue(String pattern, HashMap fields) {
      this.subMatcher = this.subMatcher.reset(pattern);
      String returnValue = pattern;
      List<String> matchList = new ArrayList<>();

      while (this.subMatcher.find()) {
         matchList.add(this.subMatcher.group(1));
      }

      for (String s : matchList) {
         if (fields.containsKey(s)) {
            returnValue = returnValue.replace("_(" + s + ")", (CharSequence)fields.get(s));
         }
      }

      return returnValue;
   }

   @Override
   public HashMap<String, Object> getFieldsAsMap(String line) throws Exception {
      if (Strings.isNullOrEmpty(line)) {
         return null;
      } else {
         this.fields.clear();
         this.dateFormatSet.clear();

         for (ParserRuleBean primaryParserRule : this.primaryParserRules) {
            this.matchAndSetAttribute(primaryParserRule, line);
         }

         this.normalizeFields(line);

         for (ParserRuleBean skipParserRule : this.skipParserRules) {
            ApplyWhenAction applyWhenCondition = skipParserRule.getApplyWhenCondition();
            if (applyWhenCondition != null && applyWhenCondition.isConditionSatisfied(this.fields)) {
               this.matchAndSetAttribute(skipParserRule, line);
            }
         }

         for (ParserRuleBean nonSkipParserRule : this.nonSkipParserRules) {
            ApplyWhenAction applyWhenCondition = nonSkipParserRule.getApplyWhenCondition();
            if (applyWhenCondition != null && applyWhenCondition.isConditionSatisfied(this.fields)) {
               this.matchAndSetAttribute(nonSkipParserRule, line);
            } else if (applyWhenCondition == null) {
               this.matchAndSetAttribute(nonSkipParserRule, line);
            }
         }

         if (!this.fields.isEmpty()) {
            this.resolveTime(line);
         } else if (this.namedDatePrefixMatcher != null) {
            this.resolveTime(line);
         }

         return this.fields;
      }
   }

   private void normalizeFields(String line) {
      if (this.fields.containsKey("_NORMALIZE_PRI")) {
         Integer priVal = NumberUtils.toInt(String.valueOf(this.fields.remove("_NORMALIZE_PRI")));
         Integer facility = priVal / 8;
         Integer severity = priVal % 8;
         this.fields.put("FACILITY", LogParserConstants.SYS_LOG_FACILITY_LIST.get(facility));
         this.fields.put("COMMON_SEVERITY", LogParserConstants.UNIX_SEVERITY_LIST.get(severity));
         this.fields.put("SEVERITY", severity);
      }

      if (this.dynamicFields != null
         && this.dynamicFields.size() > 0
         && this.keySeparator != null
         && this.fields.get("PARSER_KEY") != null
         && !this.fields.get("PARSER_KEY").equals("HEADER")) {
         List values = Arrays.asList(line.split(this.keySeparator));

         for (int index = 0; index < values.size() && index < this.dynamicFields.size(); index++) {
            this.fields.put(this.dynamicFields.get(index), values.get(index));
         }
      }
   }

   private void matchAndSetAttribute(ParserRuleBean parserRule, String line) {
      RuleTypeBean parserRuleType = parserRule.getParserRuleType();
      RuleTypeBean.PARSER_TYPE parserType = parserRuleType.getParserType();
      switch (parserType) {
         case REGEX:
            this.regexMatchAndSet(parserRule, parserRuleType, line);
            break;
         case LOGFORMAT:
            for (ParserRuleBean subParserRule : parserRuleType.getParserRules()) {
               this.matchAndSetAttribute(subParserRule, line);
            }
            break;
         case SEPARATOR:
            Matcher matcher = parserRuleType.getMatcher().reset(line);
            if (matcher.find()) {
               String extractedHeader = matcher.group(1);
               this.keySeparator = parserRuleType.getKeySeparator();
               this.dynamicFields = Arrays.asList(extractedHeader.split(parserRuleType.getKeySeparator()));
               List<String> tempList = new ArrayList<>();

               for (String dynamicField : this.dynamicFields) {
                  tempList.add(dynamicField.replace('-', '_'));
               }

               this.dynamicFields = tempList;
            }
      }
   }

   private void regexMatchAndSet(ParserRuleBean parserRule, RuleTypeBean parserRuleType, String line) {
      ArrayList<AttributeBean> attributes = parserRule.getAttributes();
      Matcher matcher;
      if (parserRule.getApplyOn() != null && this.fields.containsKey(parserRule.getApplyOn())) {
         matcher = parserRuleType.getMatcher().reset(String.valueOf(this.fields.get(parserRule.getApplyOn())));
      } else {
         matcher = parserRuleType.getMatcher().reset(line);
      }

      if (matcher.find(0)) {
         for (AttributeBean attribute : attributes) {
            if (attribute.getGroupNumber() > 0) {
               String value = matcher.group(attribute.getGroupNumber());
               if (Strings.isNullOrEmpty(value)) {
                  value = "-";
               }

               this.fields.put(attribute.getGroupName(), value);
            }
         }

         for (AttributeBean attributex : attributes) {
            if (attributex.getGroupNumber() < 0) {
               String groupType = attributex.getGroupType();
               String groupName = attributex.getGroupName();
               String groupValue = attributex.getGroupValue();
               if (groupType.equalsIgnoreCase("OPEN")) {
                  if (groupName.startsWith("DATE_FORMAT_")) {
                     this.dateFormatSet.add(groupValue);
                  } else {
                     this.fields.put(groupName, groupValue);
                  }
               } else if (groupType.equalsIgnoreCase("DERIVED")) {
                  String value = this.getDerivedValue(groupValue, this.fields);
                  if (groupName.equalsIgnoreCase("log_msg")) {
                     groupName = "MESSAGE";
                  }

                  this.fields.put(groupName, value);
               }
            }
         }
      }
   }

   private void resolveTime(String line) {
      Calendar calendar = Calendar.getInstance();
      int year = calendar.get(1);
      if (!this.dateFormatSet.isEmpty()) {
         Set<String> uniqueValues = new HashSet<>();

         for (String dateFormat : this.dateFormatSet) {
            if (uniqueValues.add(dateFormat)) {
               try {
                  SimpleDateFormat simpleDateFormat = new SimpleDateFormat(dateFormat);
                  Date date = simpleDateFormat.parse((String)this.fields.get("DATE_STRING"));
                  calendar.setTime(date);
                  if (calendar.get(1) < 1999 || this.fields.containsKey("NO_YEAR")) {
                     calendar.set(1, year);
                  }
               } catch (Exception var9) {
                  LOGGER.fine("IMPLOG : Exception while parsing date");
               }
            }
         }
      } else if (this.fields.get("TIME_STRING") != null && this.fields.get("TIME_STRING").toString().length() > 0) {
         calendar.setTimeInMillis(NumberUtils.toLong(this.fields.get("TIME_STRING").toString()));
      }

      if (this.namedDatePrefixMatcher != null) {
         this.namedDatePrefixMatcher = this.namedDatePrefixMatcher.reset(line);
         if (this.namedDatePrefixMatcher.find(0) && this.namedDatePrefixMatcher.groupCount() > 0) {
            Long time = TimeUtil.generateParsedTime(this.namedDatePrefixMatcher.namedGroups());
            calendar.setTimeInMillis(time);
         }
      }

      this.fields.put("TIME", calendar.getTimeInMillis());
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      this.fields.put("HOUR", this.hourDf.format(calendar.getTime()));
      this.fields.put("HOUROFDAY", "" + calendar.get(11));
   }
}
