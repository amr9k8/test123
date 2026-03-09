package com.manageengine.ads.fw.logparser.parser.actions;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.logparser.parser.beans.AttributeBean;
import com.manageengine.ads.fw.logparser.parser.beans.ParserRuleBean;
import com.manageengine.ads.fw.logparser.parser.beans.RuleTypeBean;
import com.manageengine.ads.fw.logparser.util.ParserFormatUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.regex.Pattern;
import org.apache.commons.lang3.math.NumberUtils;

public class ParserRuleAction {
   private static final Persistence PERSISTENCE_LITE = CommonUtil.getPersistence();
   private static SelectQuery selectQuery = null;
   private final Long formatId;
   private ArrayList<ParserRuleBean> primaryParserRuleList = null;
   private ArrayList<ParserRuleBean> skipParserRuleList = null;
   private ArrayList<ParserRuleBean> nonSkipParserRuleList = null;

   public ParserRuleAction(Long formatid) {
      this.formatId = formatid;
   }

   public ArrayList<ParserRuleBean> getPrimaryParserRuleList() throws Exception {
      if (this.primaryParserRuleList == null) {
         this.primaryParserRuleList = this.getParserRules(this.formatId, 1);
      }

      return this.primaryParserRuleList;
   }

   public ArrayList<ParserRuleBean> getSkipParserRuleList() throws Exception {
      if (this.skipParserRuleList == null) {
         this.skipParserRuleList = this.getParserRules(this.formatId, 2);
      }

      return this.skipParserRuleList;
   }

   public ArrayList<ParserRuleBean> getNonSkipParserRuleList() throws Exception {
      if (this.nonSkipParserRuleList == null) {
         this.nonSkipParserRuleList = this.getParserRules(this.formatId, 3);
      }

      return this.nonSkipParserRuleList;
   }

   private ArrayList<ParserRuleBean> getParserRules(Long formatId, Integer ruleCategory) throws Exception {
      ArrayList<ParserRuleBean> parserRules = new ArrayList<>();
      Criteria criteria = new Criteria(Column.getColumn("ADSLogParserFormats", "FORMAT_ID"), formatId, 0);
      criteria = criteria.and(Column.getColumn("ADSLogParserRules", "RULE_CATEGORY"), ruleCategory, 0);
      selectQuery.setCriteria(criteria);
      DataObject dataObject = PERSISTENCE_LITE.get(selectQuery);
      if (!dataObject.isEmpty()) {
         Iterator parserRulesIterator = dataObject.getRows("ADSLogParserRules");

         while (parserRulesIterator.hasNext()) {
            Row parserRuleRow = (Row)parserRulesIterator.next();
            Long ruleId = NumberUtils.toLong(String.valueOf(parserRuleRow.get("RULE_ID")));
            String applyOn = (String)parserRuleRow.get("APPLY_ON");
            int priority = NumberUtils.toInt(String.valueOf(parserRuleRow.get("PRIORITY")), 1);
            ParserRuleBean parserRule = new ParserRuleBean(ruleId);
            if (applyOn != null) {
               parserRule.setApplyOn(applyOn);
            }

            parserRule.setPriority(priority);
            Row ruleTypeRow = dataObject.getRow("ADSLogParserRuleType", new Criteria(Column.getColumn("ADSLogParserRuleType", "RULE_ID"), ruleId, 0));
            if (ruleTypeRow != null) {
               String parserType = String.valueOf(ruleTypeRow.get("TYPE"));
               RuleTypeBean parserRuleType = new RuleTypeBean(ruleId, RuleTypeBean.PARSER_TYPE.getParserType(parserType));
               switch (RuleTypeBean.PARSER_TYPE.getParserType(parserType)) {
                  case REGEX:
                     Pattern pattern = Pattern.compile(String.valueOf(ruleTypeRow.get("RAW_PATTERN")));
                     parserRuleType.setPattern(pattern);
                     break;
                  case LOGFORMAT:
                     String formatName = (String)ruleTypeRow.get("LOGFORMAT");
                     if (formatName != null && formatName.length() > 0) {
                        Long subFormatId = ParserFormatUtil.getFormatId(formatName);
                        parserRuleType.setParserRules(this.getParserRules(subFormatId, ruleCategory));
                     }
                     break;
                  case SEPARATOR:
                     String patternString = (String)ruleTypeRow.get("RAW_PATTERN");
                     if (patternString != null && patternString.length() > 0) {
                        Pattern rawPattern = Pattern.compile(patternString);
                        parserRuleType.setPattern(rawPattern);
                     }

                     parserRuleType.setKeySeparator((String)ruleTypeRow.get("KEY_SEPARATOR"));
               }

               parserRule.setParserRuleType(parserRuleType);
            }

            Row applyWhenRow = dataObject.getRow("ADSLogParserRuleSettings", new Criteria(Column.getColumn("ADSLogParserRuleSettings", "RULE_ID"), ruleId, 0));
            if (applyWhenRow != null) {
               String keyField = (String)applyWhenRow.get("FIELD");
               String conditionType = (String)applyWhenRow.get("CONDITION");
               String value = (String)applyWhenRow.get("VALUE");
               ApplyWhenAction applyWhenCondition = new ApplyWhenAction(ruleId, keyField, ApplyWhenAction.CONDITION.getConditionType(conditionType));
               applyWhenCondition.setValue(value);
               parserRule.setApplyWhenCondition(applyWhenCondition);
            }

            ArrayList<AttributeBean> attributes = new ArrayList<>();
            Iterator attributeIterator = dataObject.getRows(
               "ADSLogParserAttributes", new Criteria(Column.getColumn("ADSLogParserAttributes", "RULE_ID"), ruleId, 0)
            );

            while (attributeIterator.hasNext()) {
               Row attributeRow = (Row)attributeIterator.next();
               Integer groupId = NumberUtils.toInt(attributeRow.get("GROUP_NUMBER").toString());
               String groupName = (String)attributeRow.get("KEY");
               String groupType = (String)attributeRow.get("TYPE");
               String groupValue = (String)attributeRow.get("VALUE");
               AttributeBean attribute = new AttributeBean(groupId, groupName);
               attribute.setGroupType(groupType);
               attribute.setGroupValue(groupValue);
               attributes.add(attribute);
            }

            parserRule.setAttributes(attributes);
            parserRules.add(parserRule);
         }
      }

      return parserRules;
   }

   static {
      selectQuery = new SelectQueryImpl(Table.getTable("ADSLocaleDetails"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLocaleDetails", "*"));
      selectQuery.addJoin(new Join("ADSLocaleDetails", "ADSLogParserFormatVsLocale", new String[]{"LOCALE_ID"}, new String[]{"LOCALE_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserFormatVsLocale", "LOCALEMAP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserFormatVsLocale", "LOCALE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserFormatVsLocale", "FORMAT_ID"));
      selectQuery.addJoin(new Join("ADSLogParserFormatVsLocale", "ADSLogParserFormats", new String[]{"FORMAT_ID"}, new String[]{"FORMAT_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserFormats", "FORMAT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserFormats", "FORMAT_NAME"));
      selectQuery.addJoin(new Join("ADSLogParserFormatVsLocale", "ADSLogParserRules", new String[]{"LOCALEMAP_ID"}, new String[]{"LOCALEMAP_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRules", "RULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRules", "LOCALEMAP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRules", "RULE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRules", "RULE_CATEGORY"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRules", "APPLY_ON"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRules", "PRIORITY"));
      selectQuery.addJoin(new Join("ADSLogParserRules", "ADSLogParserRuleType", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "RULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "TYPE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "RAW_PATTERN"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "VALUE_SEPARATOR"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "KEY_SEPARATOR"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "LOGFORMAT"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleType", "VALUE_GROUPING_CHAR"));
      selectQuery.addJoin(new Join("ADSLogParserRules", "ADSLogParserAttributes", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserAttributes", "ATTR_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserAttributes", "RULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserAttributes", "GROUP_NUMBER"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserAttributes", "KEY"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserAttributes", "TYPE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserAttributes", "VALUE"));
      selectQuery.addJoin(new Join("ADSLogParserRules", "ADSLogParserRuleSettings", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleSettings", "APPLY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleSettings", "RULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleSettings", "FIELD"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleSettings", "VALUE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogParserRuleSettings", "CONDITION"));
   }
}
