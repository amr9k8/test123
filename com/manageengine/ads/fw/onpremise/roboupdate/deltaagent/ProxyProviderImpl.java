package com.manageengine.ads.fw.onpremise.roboupdate.deltaagent;

import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.zoho.delta.agent.ProxyProvider;
import com.zoho.tools.util.ProxyProperties;
import org.json.JSONObject;

public class ProxyProviderImpl implements ProxyProvider {
   public ProxyProperties getProxyProperties() {
      ProxyProperties proxyProperties = new ProxyProperties();
      JSONObject proxySettings = ProxyHandler.getProxySettings();
      if (!proxySettings.isEmpty()) {
         proxyProperties.setProxyAddress(proxySettings.optString("SERVER_NAME"));
         proxyProperties.setProxyPort(proxySettings.optString("PORT"));
         proxyProperties.setProxyUserName(proxySettings.optString("USER_NAME"));
         proxyProperties.setProxyPass(proxySettings.optString("PASSWORD"));
         return proxyProperties;
      } else {
         return null;
      }
   }
}
