package com.zoho.waf.api.protection;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.HttpRequestRule;
import com.zoho.waf.core.rule.KeyValuePairRuleSet;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.KeyValuePair;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.Map;
import java.util.Map.Entry;

public class HttpRequestHeaderValidation {
   private HttpRequestDefinition request;
   private Rule cookieRule;
   private KeyValuePairRuleSet headerPolicy;

   HttpRequestHeaderValidation(HttpRequestRule requestRule, HttpRequestDefinition request) {
      this.request = request;
      this.cookieRule = requestRule.getCookieRule();
      this.headerPolicy = (KeyValuePairRuleSet)requestRule.getHeaderRule();
   }

   boolean validate() throws ValidationException, ParseException, RuleException {
      boolean isMatched = false;
      Map<String, String[]> headers = this.request.getHeaderMap();

      for (Entry<String, String[]> headerEntry : headers.entrySet()) {
         String headerName = headerEntry.getKey();
         if (HttpRequestHeaderValidation.HEADER_NAME.COOKIE.name().equalsIgnoreCase(headerName) && this.cookieRule != null) {
            isMatched = this.validateCookie();
         } else {
            KeyValuePair keyValuePair = new KeyValuePair(headerName, headerEntry.getValue());
            isMatched = Validator.validate(this.headerPolicy, keyValuePair).isMatched();
            if (!isMatched) {
               return false;
            }
         }
      }

      return isMatched;
   }

   boolean validateCookie() throws ValidationException, ParseException, RuleException {
      Map<String, String> cookies = this.request.getAllCookies();
      return Validator.validate(this.cookieRule, cookies).isMatched();
   }

   public static enum HEADER_NAME {
      COOKIE;

      // $VF: synthetic method
      private static HttpRequestHeaderValidation.HEADER_NAME[] $values() {
         return new HttpRequestHeaderValidation.HEADER_NAME[]{COOKIE};
      }
   }
}
