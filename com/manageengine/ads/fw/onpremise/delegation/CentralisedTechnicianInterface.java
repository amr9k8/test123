package com.manageengine.ads.fw.onpremise.delegation;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public interface CentralisedTechnicianInterface {
   Long getDefaultRoleId();

   boolean canSyncTechnician(String var1, String var2, JSONObject var3, JSONArray var4, Long var5);

   int getTechnicianAddLimit();

   boolean isValidTechnicianPassword(String var1, String var2);

   JSONObject getPasswordPolicy(ADSResourceBundle var1);

   boolean hideUndelegatedComponents(Long var1);

   boolean isProductSupported(Long var1);

   default void postUpdateAction(JSONObject handlerResponse) {
   }

   default void postDeleteAction(JSONObject handlerResponse) {
   }

   default void checkProductAllowedToDisplay(List<Long> ctmEnabledProducts) {
   }
}
