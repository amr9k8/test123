package com.manageengine.ads.fw.common.api;

import com.manageengine.ads.fw.common.api.rest.annotation.RestAnnotationResolver;
import com.manageengine.ads.fw.common.exception.ADSErrorInterface;
import java.net.URL;
import org.json.JSONObject;

public interface RestAPIAdapter {
   JSONObject getServletAPIClass();

   boolean isValidPathResource(String var1);

   URL getHelpLink(ADSErrorInterface var1);

   RestAnnotationResolver getRestAnnotationResolver();
}
