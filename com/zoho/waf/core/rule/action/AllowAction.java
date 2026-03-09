package com.zoho.waf.core.rule.action;

import com.zoho.waf.util.format.DataFormat;

public class AllowAction extends ThrowAction {
   public static final AllowAction ALLOW_ACTION = new AllowAction();

   private AllowAction() {
      this.matchCriteria = false;
   }

   public AllowAction(DataFormat actionRO) {
      super(actionRO);
      this.matchCriteria = false;
   }

   public AllowAction(String name, String description) {
      super(name, description, false);
   }

   @Override
   public Action.ACTION_TYPE getType() {
      return Action.ACTION_TYPE.ALLOW;
   }
}
