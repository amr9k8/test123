package com.manageengine.ads.fw.common.api;

import java.util.Properties;

public interface RestAPIErrorHandler {
   Properties getErrorProperties(String var1);

   Properties getErrorProperties(String var1, Properties var2);
}
