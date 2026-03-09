package com.manageengine.idmf.fw.iamapps.server.scim;

import com.manageengine.ads.fw.common.util.HttpUtil.HttpResult;
import org.json.JSONObject;

public interface IDMSCIMInterface {
   JSONObject getUserProps(Long var1);

   boolean verifySCIMApiDetails(JSONObject var1) throws Exception;

   HttpResult processSCIMHttpRequest(JSONObject var1, String var2, JSONObject var3) throws Exception;

   String getSCIMApiErrorMessage(HttpResult var1, boolean var2) throws Exception;

   String[] getSCIMSchemas(String var1);

   boolean isSAMLRequiredForSCIMConfig();

   long getConsumedLicenseCount(Long var1);

   boolean hasMaxLicenseCountField();
}
