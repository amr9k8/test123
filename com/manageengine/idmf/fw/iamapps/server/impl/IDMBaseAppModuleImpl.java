package com.manageengine.idmf.fw.iamapps.server.impl;

import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppModuleInterface;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMBaseAppModuleImpl implements IDMAppModuleInterface {
   @Override
   public void validateFormDetails(JSONObject configParams, boolean isUpdateConfig) throws Exception {
   }

   @Override
   public void preAdd(JSONObject configParams, boolean isUpdateConfig, boolean isCustomApp) throws Exception {
   }

   @Override
   public void postAdd(JSONObject configParams, boolean isUpdateConfig, Long configId) {
   }

   @Override
   public void clearAppConfigCache(Long configId) {
   }

   @Override
   public void disable(JSONObject configParams) {
   }

   @Override
   public void handleAdvConfiguration(long appId, long appConfigId) {
   }

   @Override
   public void handleEntityAssignment(long appConfigID, String entitySelected, JSONObject requestData, JSONArray errorsArray) {
   }

   @Override
   public void handleEntityUnAssignment(long appConfigID, String entitySelected, JSONObject requestData, JSONArray errorsArray) {
   }

   @Override
   public String getDefaultAttribForModule(long appId, String defAttributeColumn) {
      return null;
   }

   @Override
   public void getModuleAppConfigProps(Long configId, String appName, JSONObject attributes, Boolean isModuleEnabled, Boolean isClientProps) {
   }

   @Override
   public void getIDPConfigDetails(JSONObject request, JSONObject idpDetails) {
   }

   @Override
   public void getDefaultConfigParams(List<String> defaultConfigParams) {
   }

   @Override
   public void constructIdpLoginUrl(Long appConfigId, JSONObject appConfigProps, String mappedUsername) {
   }

   @Override
   public boolean isAppAllowedForUserAccess(Long appConfigId) {
      return true;
   }

   @Override
   public String[] getModuleConfigParams() {
      return new String[0];
   }

   @Override
   public Long[] getModuleSupportedBit() {
      return new Long[0];
   }

   @Override
   public void removeModuleConfigParams(JSONObject configParams) {
   }
}
