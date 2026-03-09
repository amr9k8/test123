package com.manageengine.idmf.fw.iamapps.server.scim;

public class IDMSCIMAppUser {
   private Long provisioningStatus;
   private String provisioningRemarks;
   private String userAppExternalId;

   private IDMSCIMAppUser() {
   }

   public static IDMSCIMAppUser getInstance() {
      return new IDMSCIMAppUser();
   }

   public void setProvisioningStatus(Long status) {
      this.provisioningStatus = status;
   }

   public void setProvisioningRemarks(String remarks) {
      this.provisioningRemarks = remarks;
   }

   public void setUserAppExternalId(String userAppExternalId) {
      this.userAppExternalId = userAppExternalId;
   }

   public Long getProvisioningStatus() {
      return this.provisioningStatus;
   }

   public String getProvisioningRemarks() {
      return this.provisioningRemarks;
   }

   public String getUserAppExternalId() {
      return this.userAppExternalId;
   }
}
