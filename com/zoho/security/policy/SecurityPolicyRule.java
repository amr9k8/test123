package com.zoho.security.policy;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONException;
import org.json.JSONObject;

public class SecurityPolicyRule {
   private static final Logger LOGGER = Logger.getLogger(SecurityPolicyRule.class.getName());
   protected String principal = null;
   protected String principalValue = null;
   protected String access = null;
   protected String operation = null;
   protected List<SecurityPolicyHandler> handlers = null;

   public SecurityPolicyRule(String principal, String principalValue, String access, String operation) {
      this.principal = principal;
      this.principalValue = principalValue;
      this.access = access;
      this.operation = operation;
   }

   public SecurityPolicyRule(JSONObject json) {
      this(json, true);
   }

   public SecurityPolicyRule(JSONObject json, boolean defaultStruct) {
      if (defaultStruct) {
         try {
            this.principal = json.getString("PRINCIPAL");
            this.principalValue = json.getString("VALUE");
            this.operation = json.getString("OPERATION");
            this.access = json.getString("ACCESS");
            JSONObject policy = json.getJSONObject("POLICY");
            if (policy == null || policy.length() == 0) {
               throw new SecurityPolicyException("INVALID_JSON_FORMAT");
            }

            for (Object type : policy.keySet()) {
               String policyType = (String)type;
               this.addHandler(SecurityPolicyHandler.getInstance(policyType, policy.getString(policyType)));
            }
         } catch (JSONException var7) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while creating SecurityPolicyRule instance for the JSONObject : {0}, Message : {1} ",
               new Object[]{json, var7.getMessage()}
            );
            throw new SecurityPolicyException("INVALID_JSON_FORMAT");
         }
      }
   }

   public String getPrincipal() {
      return this.principal;
   }

   public String getPrincipalValue() {
      return this.principalValue;
   }

   public String getAccess() {
      return this.access;
   }

   public String getOperation() {
      return this.operation;
   }

   protected void addHandler(SecurityPolicyHandler handler) {
      if (this.handlers == null) {
         this.handlers = new ArrayList<>();
      }

      this.handlers.add(handler);
   }

   public List<SecurityPolicyHandler> getHandlers() {
      return this.handlers;
   }

   public boolean isAccessAllowed(HttpServletRequest request) {
      if (this.handlers == null) {
         return false;
      } else {
         boolean match = true;

         for (SecurityPolicyHandler handler : this.handlers) {
            if (!match) {
               break;
            }

            match = handler.isAccessAllowed(request);
         }

         return "allow".equals(this.access) ? match : !match;
      }
   }
}
