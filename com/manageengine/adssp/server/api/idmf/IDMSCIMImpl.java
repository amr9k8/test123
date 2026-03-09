package com.manageengine.adssp.server.api.idmf;

import com.manageengine.idmf.fw.iamapps.server.scim.IDMAbstractBaseSCIMImpl;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler;
import org.json.JSONObject;

public class IDMSCIMImpl extends IDMAbstractBaseSCIMImpl {
   public JSONObject getUserProps(Long aLong) {
      return null;
   }

   public boolean isSAMLRequiredForSCIMConfig() {
      return true;
   }

   public long getConsumedLicenseCount(Long appConfigId) {
      return IDMSCIMHandler.getProvisionedUsersCount(appConfigId);
   }

   public boolean hasMaxLicenseCountField() {
      return true;
   }
}
