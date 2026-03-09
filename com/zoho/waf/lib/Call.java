package com.zoho.waf.lib;

import com.zoho.waf.lib.error.CallException;

public interface Call<E, CE extends CallException> {
   void before() throws CE;

   void after() throws CE;

   void error(E var1) throws CE;
}
