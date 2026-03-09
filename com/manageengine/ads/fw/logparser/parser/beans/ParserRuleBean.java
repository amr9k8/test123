package com.manageengine.ads.fw.logparser.parser.beans;

import com.manageengine.ads.fw.logparser.parser.actions.ApplyWhenAction;
import java.util.ArrayList;

public class ParserRuleBean {
   private final Long ruleId;
   private RuleTypeBean parserRuleType = null;
   private ApplyWhenAction applyWhenCondition = null;
   private ArrayList<AttributeBean> attributes = null;
   private String applyOn = null;
   private int priority = 1;

   public ParserRuleBean(Long ruleId) {
      this.ruleId = ruleId;
   }

   public boolean isEmpty() {
      return this.attributes.isEmpty();
   }

   public RuleTypeBean getParserRuleType() {
      return this.parserRuleType;
   }

   public void setParserRuleType(RuleTypeBean parserRuleType) {
      this.parserRuleType = parserRuleType;
   }

   public ArrayList<AttributeBean> getAttributes() {
      return this.attributes;
   }

   public void setAttributes(ArrayList<AttributeBean> attributes) {
      this.attributes = attributes;
   }

   public Long getRuleId() {
      return this.ruleId;
   }

   public ApplyWhenAction getApplyWhenCondition() {
      return this.applyWhenCondition;
   }

   public void setApplyWhenCondition(ApplyWhenAction applyWhenCondition) {
      this.applyWhenCondition = applyWhenCondition;
   }

   public String getApplyOn() {
      return this.applyOn;
   }

   public void setApplyOn(String applyOn) {
      this.applyOn = applyOn;
   }

   public int getPriority() {
      return this.priority;
   }

   public void setPriority(int priority) {
      this.priority = priority;
   }
}
