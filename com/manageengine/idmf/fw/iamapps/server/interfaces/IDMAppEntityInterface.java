package com.manageengine.idmf.fw.iamapps.server.interfaces;

import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IDMAppEntityInterface {
   int getAssignedEntityCount(Long var1);

   JSONObject getAssignedEntityDetails(Long var1, JSONObject var2) throws Exception;

   JSONObject getUnassignedEntityDetails(Long var1, JSONObject var2) throws Exception;

   JSONObject getAllEntityDetails(JSONObject var1) throws Exception;

   boolean assignEntityDetails(Long var1, JSONObject var2) throws Exception;

   boolean unassignEntityDetails(Long var1, JSONObject var2) throws Exception;

   boolean deleteEntityDetail(Long var1);

   ArrayList getEntityMappedAppConfigIds(Long var1, ArrayList var2);

   ArrayList getMappedAppConfigIds(Long var1);

   void handleUserProvisioning(Long var1, JSONArray var2, Long var3, JSONArray var4);

   void setAdditionalAppAttributes(Long var1, JSONObject var2);

   Boolean isAppAssignedForEntity(JSONObject var1, Long var2);

   JSONObject getSummaryViewData(JSONObject var1) throws Exception;
}
