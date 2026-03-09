package com.zoho.me.security.alert.common.ec;

import com.zoho.me.security.alert.common.ProductSpecificFormData;
import org.json.JSONObject;

public class AlertCommonECData {
   private String[] contactArr = null;
   private String telephone = null;
   private String product = null;
   private JSONObject creatorReq = null;
   private String installationID = null;
   private String orgName = null;
   private String country = null;
   private String state = null;
   private String contacts = null;
   private ProductSpecificFormData psf = null;
   private boolean optIn = false;

   public AlertCommonECData(String product) {
      this.creatorReq = new JSONObject();
      this.product = product;
      this.creatorReq.put("Product", product);
   }

   public void setContacts(String contacts) {
      this.contacts = contacts.toLowerCase();
      if (this.contacts != null && !this.contacts.trim().equals("")) {
         this.contactArr = this.contacts.split(",");

         try {
            this.creatorReq.put("contacts", this.contacts);
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }
   }

   public void setTelephone(String telephone) {
      this.telephone = telephone;
      this.creatorReq.put("Telephone_number", telephone);
   }

   public void setProduct(String product) {
      this.product = product;
   }

   public void setInstalltionID(String installationID) {
      this.installationID = installationID;
      if (this.installationID != null) {
         this.creatorReq.put("installationid", this.installationID);
      }
   }

   public void setOrgName(String orgName) {
      this.orgName = orgName;
      if (this.orgName != null && !this.orgName.equals("")) {
         this.creatorReq.put("Organization_name", this.orgName);
      }
   }

   public void setCountry(String country) {
      this.country = country;
      if (this.country != null && !this.country.equals("")) {
         this.creatorReq.put("Country", this.country);
      }
   }

   public void setState(String state) {
      this.state = state;
      if (this.state != null && !this.state.equals("")) {
         this.creatorReq.put("State", this.state);
      }
   }

   public void doAutoDoubleOptIn(boolean optIn) {
      this.optIn = optIn;
      if (this.optIn) {
         this.creatorReq.put("Auto_Double_OptIn", "true");
      }
   }

   public void setProductSpecificFormData(ProductSpecificFormData psf) {
      this.psf = psf;
   }

   public String[] getContacts() {
      return this.contactArr;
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
