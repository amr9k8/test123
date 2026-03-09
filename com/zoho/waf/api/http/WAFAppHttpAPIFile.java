package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.UploadFileRule;
import com.zoho.waf.core.type.def.UploadedFileDefinition;
import com.zoho.waf.util.format.DataFormat;
import java.util.logging.Logger;

public class WAFAppHttpAPIFile extends WAFAppHttpAPIComponent {
   private static final Logger LOGGER = Logger.getLogger(WAFAppHttpAPIFile.class.getName());
   private UploadFileRule uploadFileRule;

   public WAFAppHttpAPIFile(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
   }

   public WAFAppHttpAPIFile(String paramName, UploadedFileDefinition fileItem) throws RuleException {
      super(paramName);
      if (fileItem != null) {
         RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
         this.uploadFileRule = new UploadFileRule(ruleEngineManager, null, this.name, fileItem);
         this.uploadFileRule.create();
      }
   }

   @Override
   protected void initValueRule(DataFormat fileRuleDataFormat) throws RuleException {
   }

   public UploadFileRule getValueRule() {
      return this.uploadFileRule;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Rule getValueRule() {
      return this.getValueRule();
   }
}
