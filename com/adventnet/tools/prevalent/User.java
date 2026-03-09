package com.adventnet.tools.prevalent;

import java.util.ArrayList;

public class User {
   private String name = null;
   private String company = null;
   private String emailId = null;
   private String macId = null;
   private String days;
   private String date = null;
   private String licenseType = null;
   private String key = null;
   private ArrayList mapIds = null;
   private ArrayList codedIds = null;
   private String product = null;
   private float version;
   private String noOfRTLicense = null;
   private String emailRestrict = null;
   private String generatedDate = null;
   private String maxTrialPeriod = null;
   private String acntrlBasedTrial = null;
   private String noAllowed = null;
   private String expiryRelative = null;

   public User() {
      this.mapIds = new ArrayList();
      this.codedIds = new ArrayList();
   }

   public void setName(String uName) {
      this.name = uName;
   }

   public String getName() {
      return this.name;
   }

   public void setCompanyName(String uCompany) {
      this.company = uCompany;
   }

   public String getCompanyName() {
      return this.company;
   }

   public void setMailId(String mailId) {
      this.emailId = mailId;
   }

   public String getMailId() {
      return this.emailId;
   }

   public void setMacId(String macAdd) {
      this.macId = macAdd;
   }

   public String getMacId() {
      return this.macId;
   }

   public void setNumberOfDays(String totalDays) {
      this.days = totalDays;
   }

   public String getNumberOfDays() {
      return this.days;
   }

   public void setExpiryDate(String expDate) {
      this.date = expDate;
   }

   public String getExpiryDate() {
      return this.date;
   }

   public void setLicenseType(String lType) {
      this.licenseType = lType;
   }

   public String getLicenseType() {
      return this.licenseType;
   }

   public void setKey(String lKey) {
      this.key = lKey;
   }

   public String getKey() {
      return this.key;
   }

   public void addID(String mapId) {
      this.mapIds.add(mapId);
   }

   public ArrayList getIDs() {
      return this.mapIds;
   }

   public void addCodedID(String mapId) {
      this.codedIds.add(mapId);
   }

   public ArrayList getCodedIDs() {
      return this.codedIds;
   }

   public void setNoOfRTLicense(String rt) {
      this.noOfRTLicense = rt;
   }

   public void setEmailRestrict(String er) {
      this.emailRestrict = er;
   }

   public String getNoOfRTLicense() {
      return this.noOfRTLicense;
   }

   public String getEmailRestrict() {
      return this.emailRestrict;
   }

   public void setGeneratedDate(String date) {
      this.generatedDate = date;
   }

   public String getGeneratedDate() {
      return this.generatedDate;
   }

   public void setMaxTrialPeriod(String date) {
      this.maxTrialPeriod = date;
   }

   public String getMaxTrialPeriod() {
      return this.maxTrialPeriod;
   }

   public void setTrialMACPolicy(String acntrl) {
      this.acntrlBasedTrial = acntrl;
   }

   public String getTrialMACPolicy() {
      return this.acntrlBasedTrial;
   }

   public void setDownloadPerEmailID(String na) {
      this.noAllowed = na;
   }

   public String getDownloadPerEmailID() {
      return this.noAllowed;
   }

   public void setExpiryRelative(String er) {
      this.expiryRelative = er;
   }

   public String getExpiryRelative() {
      return this.expiryRelative;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append(" Name:" + this.name);
      buf.append(" Company:" + this.company);
      buf.append(" Email:" + this.emailId);
      buf.append(" Mac:" + this.macId);
      buf.append(" Days:" + this.days);
      buf.append(" Date:" + this.date);
      buf.append(" Max. Eval Days:" + this.maxTrialPeriod);
      buf.append(" Is Trial MAC based:" + this.acntrlBasedTrial);
      buf.append(" Type:" + this.licenseType);
      buf.append(" Key:" + this.key);
      buf.append(" ID:" + this.mapIds);
      buf.append(" Coded ID:" + this.codedIds);
      return buf.toString();
   }
}
