package com.zoho.security.api.wrapper;

public interface PatternMatcher {
   boolean matches(CharSequence var1);

   boolean find(CharSequence var1);

   boolean find(CharSequence var1, int var2);

   String replaceFirst(CharSequence var1, String var2);

   String replaceAll(CharSequence var1, String var2);

   String[] split(String var1);

   String[] split(String var1, int var2);

   String getPattern();
}
