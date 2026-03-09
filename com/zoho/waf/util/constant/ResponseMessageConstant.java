package com.zoho.waf.util.constant;

import org.json.JSONObject;

public class ResponseMessageConstant {
   public static final String MESSAGE_KEY = "MESSAGE";
   public static final JSONObject SUCCESS_RESPONSE = new JSONObject();

   static {
      SUCCESS_RESPONSE.put("STATUS", 200);
      SUCCESS_RESPONSE.put("MESSAGE", "SUCCESS");
   }
}
