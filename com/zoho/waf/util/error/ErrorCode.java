package com.zoho.waf.util.error;

public interface ErrorCode {
   int getStatusCode();

   String getMessage();

   String getLocalizedMessage();
}
