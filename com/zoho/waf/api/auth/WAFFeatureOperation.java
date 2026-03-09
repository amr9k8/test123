package com.zoho.waf.api.auth;

import com.zoho.waf.util.StringUtil;
import java.util.List;

public class WAFFeatureOperation {
   private String name;
   private List<String> operation;

   public WAFFeatureOperation(String name, String operations) {
      this.name = name;
      if (operations != null) {
         this.operation = StringUtil.splitToList(',', operations.toLowerCase());
      }
   }

   public boolean containsOperation(String operationName) {
      return operationName == null ? true : this.operation != null && this.operation.contains(operationName);
   }
}
