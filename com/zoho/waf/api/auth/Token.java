package com.zoho.waf.api.auth;

public interface Token {
   String getValue();

   boolean isValid();
}
