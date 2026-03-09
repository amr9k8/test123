package com.manageengine.idmf.fw.iamapps.server.impl;

import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppEntityInterface;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMDefaultApplicationEntityImpl implements IDMAppEntityInterface {
   @Override
   public int getAssignedEntityCount(Long configId) {
      return 0;
   }

   @Override
   public JSONObject getAssignedEntityDetails(Long configId, JSONObject requestData) throws Exception {
      return new JSONObject();
   }

   @Override
   public JSONObject getUnassignedEntityDetails(Long configId, JSONObject requestData) throws Exception {
      return null;
   }

   @Override
   public JSONObject getAllEntityDetails(JSONObject requestData) throws Exception {
      return null;
   }

   @Override
   public boolean assignEntityDetails(Long configId, JSONObject requestData) throws Exception {
      return false;
   }

   @Override
   public boolean unassignEntityDetails(Long configId, JSONObject requestData) throws Exception {
      return false;
   }

   @Override
   public boolean deleteEntityDetail(Long configId) {
      return false;
   }

   @Override
   public ArrayList getEntityMappedAppConfigIds(Long entityID, ArrayList appConfigIds) {
      return new ArrayList();
   }

   @Override
   public ArrayList getMappedAppConfigIds(Long entityID) {
      return new ArrayList();
   }

   @Override
   public void setAdditionalAppAttributes(Long configID, JSONObject appConfigProps) {
   }

   @Override
   public void handleUserProvisioning(Long configID, JSONArray selEntities, Long scimOperation, JSONArray errorsArray) {
   }

   @Override
   public Boolean isAppAssignedForEntity(JSONObject userObject, Long appConfigId) {
      return true;
   }

   @Override
   public JSONObject getSummaryViewData(JSONObject requestData) throws Exception {
      return new JSONObject();
   }
}
