package com.zoho.waf.old.rule.policy;

import com.zoho.waf.old.rule.RuleException;
import org.w3c.dom.Element;

public class WAFPolicyFactory {
   public static Policy getPolicy(Policy wafPolicy, Policy.POLICY_TYPE type, Element templateElement) throws RuleException, WAFPolicyException {
      if (type == null) {
         throw new WAFPolicyException(WAFPolicyErrorCode.ERROR_POLICY_NOT_SUPPORTED);
      } else {
         switch (type) {
            case JSONOBJECT:
               return new JSONObjectPolicy(wafPolicy, templateElement, type);
            case JSONARRAY:
               return new Policy(wafPolicy, templateElement, type);
            case REGEXP:
               return new RegexpPolicy(wafPolicy, templateElement, type);
            default:
               return null;
         }
      }
   }

   public static Policy getPolicy(Policy parentPolicy, String learnedPolicyName, Policy.POLICY_TYPE type) {
      switch (type) {
         case JSONOBJECT:
            return new JSONObjectPolicy(parentPolicy, learnedPolicyName, type);
         case JSONARRAY:
            return new Policy(parentPolicy, learnedPolicyName, type);
         default:
            return null;
      }
   }

   static Policy.POLICY_TYPE getPolicyType(String nodeName) {
      switch (nodeName) {
         case "regexp-policy":
            return Policy.POLICY_TYPE.REGEXP;
         case "jsonobject-policy":
            return Policy.POLICY_TYPE.JSONOBJECT;
         case "jsonarray-policy":
            return Policy.POLICY_TYPE.JSONARRAY;
         default:
            return null;
      }
   }

   public static String getPolicyTag(Policy.POLICY_TYPE nodeName) {
      switch (nodeName) {
         case JSONOBJECT:
            return "jsonobject-policy";
         case JSONARRAY:
            return "jsonarray-policy";
         case REGEXP:
            return "regexp-policy";
         default:
            return null;
      }
   }
}
