package com.manageengine.ads.fw.common.domain;

import java.util.List;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public interface ADSDomainInterface {
   JSONObject getDomainDetails(String var1, String var2) throws Exception;

   boolean checkDomainExists(String var1) throws Exception;

   List<String> getDCList(String var1) throws Exception;

   Properties getDomainCredentialValues(String var1, String var2) throws Exception;

   Properties getDomainCredentialValues(Long var1) throws Exception;

   JSONArray getAllDomainDetails() throws Exception;

   JSONArray getAllDomainDetails(Long var1) throws Exception;
}
