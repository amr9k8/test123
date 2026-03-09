package com.zoho.authentication;

import java.util.List;
import java.util.Locale;

public interface AuthInterface {
   Long getAccountID();

   String getLoginName();

   Long getUserID();

   Locale getLocale();

   boolean isUserExists(String var1);

   boolean isUserAuthenticated();

   List<Long> getAccountIDs(List<String> var1) throws Exception;
}
