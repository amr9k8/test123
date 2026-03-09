package com.zoho.me.security.alert.common;

import org.json.JSONObject;

public class AlertCommonData {
   private String primaryEmail = null;
   private String[] additionalContacts = null;
   private String telephone = null;
   private String product = null;
   private JSONObject creatorReq = null;
   private String installationID = null;
   private String orgName = null;
   private String country = null;
   private String state = null;
   private String ccs = null;
   private boolean skip = false;
   private ProductSpecificFormData psf = null;

   public AlertCommonData(String product) {
      this.creatorReq = new JSONObject();
      this.product = product.trim();
      this.creatorReq.put("Product", product);
   }

   public void setPrimaryContact(String primaryEmail) {
      this.primaryEmail = primaryEmail.trim().toLowerCase();
      this.creatorReq.put("Primary_contact_email", this.primaryEmail);
   }

   public void skipContactUpdate(boolean skip) {
      this.skip = skip;
   }

   public void setTelephone(String telephone) {
      this.telephone = telephone != null ? telephone.trim() : null;
      this.creatorReq.put("Telephone_number", telephone);
   }

   public void setProduct(String product) {
      this.product = product.trim();
   }

   protected void setInstalltionID(String installationID) {
      this.installationID = installationID;
      if (this.installationID != null) {
         this.creatorReq.put("installationid", this.installationID);
      }
   }

   public void setOrgName(String orgName) {
      this.orgName = orgName;
      if (this.orgName != null && !this.orgName.equals("")) {
         this.creatorReq.put("Organization_name", this.orgName.trim());
      }
   }

   public void setCountry(String country) {
      this.country = country;
      if (this.country != null && !this.country.equals("")) {
         this.creatorReq.put("Country", this.country.trim());
      }
   }

   public void setState(String state) {
      this.state = state;
      if (this.state != null && !this.state.equals("")) {
         this.creatorReq.put("State", this.state.trim());
      }
   }

   public void setCcs(String ccs) {
      this.ccs = ccs != null ? ccs.trim().toLowerCase() : null;
      if (this.ccs != null && !this.ccs.trim().equals("")) {
         this.creatorReq.put("Ccs", this.ccs);
      }
   }

   public void setProductSpecificFormData(ProductSpecificFormData psf) {
      this.psf = psf;
   }

   public String getPrimaryContact() {
      return this.primaryEmail;
   }

   public String[] getAdditionalContacts() {
      return this.additionalContacts;
   }

   public String getTelephone() {
      return this.telephone;
   }

   public String getProduct() {
      return this.product;
   }

   public ProductSpecificFormData getProductSpecificFormData() {
      return this.psf;
   }

   public JSONObject getInsertReq() {
      return this.creatorReq;
   }
}
