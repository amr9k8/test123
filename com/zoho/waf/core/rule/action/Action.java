package com.zoho.waf.core.rule.action;

import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public abstract class Action {
   public static final String NAME = "NAME";
   public static final String DESCRIPTION = "DESCRIPTION";
   public static final String TYPE = "TYPE";
   public static final String MATCH_CRITERIA = "MATCH_CRITERIA";
   private String name;
   private String desc;
   protected boolean matchCriteria;

   public Action() {
   }

   public Action(DataFormat data) {
      this.name = data.getString("NAME");
      this.desc = data.getString("DESCRIPTION");
      this.matchCriteria = WAFCommonUtil.toBoolean(data.get("MATCH_CRITERIA"));
   }

   public Action(String name, String description, boolean matchCriteria) {
      this.name = name;
      this.desc = description;
      this.matchCriteria = matchCriteria;
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.desc;
   }

   public abstract Action.ACTION_TYPE getType();

   public abstract void doAction(Object var1, Rule var2, ValidationResult var3) throws GeneralException;

   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = formatter.newInstance();
      if (this.name != null) {
         ro.put("NAME", this.name);
      }

      ro.put("MATCH_CRITERIA", this.matchCriteria);
      ro.put("TYPE", this.getType().name());
      return ro;
   }

   public boolean getMatchCriteria() {
      return this.matchCriteria;
   }

   public static enum ACTION_TYPE {
      ALLOW,
      BLOCK,
      EVENT,
      RULE,
      COUNT,
      NOTIFICATION,
      CAPTCHA,
      VULNERABILITY;

      // $VF: synthetic method
      private static Action.ACTION_TYPE[] $values() {
         return new Action.ACTION_TYPE[]{ALLOW, BLOCK, EVENT, RULE, COUNT, NOTIFICATION, CAPTCHA, VULNERABILITY};
      }
   }
}
