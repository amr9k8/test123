package com.adventnet.tools.prevalent;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

public class InputFileParser extends DefaultHandler {
   private ArrayList usersMap = null;
   private ArrayList userNameList = null;
   private ArrayList licenseeMap = null;
   private User user = null;
   private Details details = null;
   private Component comp = null;
   private NSComponent nsComp = null;
   private DataClass data = null;
   private String licenseeDetailsID = null;
   private String cDATAID = null;
   private String propertyID = null;
   private String previousID = null;
   private String licenseString = null;
   private StringBuffer wholeBuffer = null;
   private Group group = null;
   private SubGroup subGroup = null;

   public InputFileParser(String filePath) throws Exception {
      this.usersMap = new ArrayList();
      this.userNameList = new ArrayList();
      this.licenseeMap = new ArrayList();
      this.wholeBuffer = new StringBuffer();
      this.parse(filePath);
   }

   public DataClass getDataClass() {
      return new DataClass(this.usersMap, this.licenseeMap, this.userNameList, this.licenseString, this.wholeBuffer);
   }

   private void parse(String str) throws Exception {
      SAXParserFactory factory = SAXParserFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
      factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      factory.setXIncludeAware(false);
      SAXParser saxParser = factory.newSAXParser();
      File ff = new File(str);
      if (ff.exists()) {
         saxParser.parse(new File(str), this);
      } else {
         if (!str.startsWith("http://")) {
            throw new Exception("License File " + str + " is invalid.");
         }

         URL fileUrl = new URL(str);
         HttpURLConnection confFileConnection = (HttpURLConnection)fileUrl.openConnection();
         InputStream fis = confFileConnection.getInputStream();
         saxParser.parse(fis, this);
      }
   }

   @Override
   public void startElement(String namespaceURI, String lName, String qName, Attributes at) throws SAXException {
      if (lName.equals("UserInfo")) {
         this.user = new User();
         String name = at.getValue(at.getIndex("Name"));
         this.user.setName(name);
         this.usersMap.add(name);
         this.userNameList.add(name);
         this.usersMap.add(this.user);
         String company = at.getValue(at.getIndex("CompanyName"));
         this.user.setCompanyName(company);
         String emailId = at.getValue(at.getIndex("EmailID"));
         this.user.setMailId(emailId);
         String macId = at.getValue(at.getIndex("ACNTRL"));
         this.user.setMacId(macId);
         String date = at.getValue(at.getIndex("ExpiryDate"));
         this.user.setExpiryDate(date);
         String days = at.getValue(at.getIndex("NoOfDays"));
         this.user.setNumberOfDays(days);
         String type = at.getValue(at.getIndex("LicenseType"));
         this.user.setLicenseType(type);
         int rtNumber = at.getIndex("NoOfRTLicense");
         String rtLicense = null;
         if (rtNumber != -1) {
            rtLicense = at.getValue(rtNumber);
            this.user.setNoOfRTLicense(rtLicense);
         }

         int resIndex = at.getIndex("EmailRestrict");
         String restrict = null;
         if (resIndex != -1) {
            restrict = at.getValue(resIndex);
            this.user.setEmailRestrict(restrict);
         }

         int allowed = at.getIndex("DownloadPerEmailID");
         String na = null;
         if (allowed != -1) {
            na = at.getValue(allowed);
            this.user.setDownloadPerEmailID(na);
         }

         int relative = at.getIndex("IsExpiryRelative");
         String rel = null;
         if (relative != -1) {
            rel = at.getValue(relative);
            this.user.setExpiryRelative(rel);
         }

         int genIndex = at.getIndex("GeneratedDate");
         String generatedDate = null;
         if (genIndex != -1) {
            generatedDate = at.getValue(genIndex);
            this.user.setGeneratedDate(generatedDate);
         }

         String maxEvalPeriod = at.getValue(at.getIndex("MaxEvalPeriod"));
         if (maxEvalPeriod != null) {
            this.user.setMaxTrialPeriod(maxEvalPeriod);
         }

         String isMacBased = at.getValue(at.getIndex("IsACNTRLPolicy"));
         if (isMacBased != null) {
            this.user.setTrialMACPolicy(isMacBased);
         }

         String key = at.getValue(at.getIndex("Key"));
         if (key == null) {
            key = Encode.getKey(
               name, company, emailId, macId, date, days, type, null, null, null, null, rtLicense, restrict, generatedDate, maxEvalPeriod, isMacBased, na, rel
            );
         }

         this.user.setKey(key);
      } else if (lName.equals("ID")) {
         this.cDATAID = "ID";
      } else if (lName.equals("LicenseeDetails")) {
         this.details = new Details();
         this.licenseeDetailsID = at.getValue(at.getIndex("ID"));
         this.licenseeMap.add(this.licenseeDetailsID);
         this.licenseeMap.add(this.details);
         this.wholeBuffer.append(this.licenseeDetailsID);
         this.details.setID(this.licenseeDetailsID);
      } else if (lName.equals("Product")) {
         String namex = at.getValue(at.getIndex("Name"));
         this.details.setProductName(namex);
         this.wholeBuffer.append(namex);
         String version = at.getValue(at.getIndex("Version"));
         this.details.setProductVersion(version);
         this.wholeBuffer.append(version);
         String typex = at.getValue(at.getIndex("Type"));
         this.details.setProductLicenseType(typex);
         this.wholeBuffer.append(typex);
         String category = at.getValue(at.getIndex("Category"));
         this.details.setProductCategory(category);
         this.wholeBuffer.append(category);
      } else if (lName.equals("Component")) {
         this.propertyID = "Component";
         this.comp = new Component();
         this.details.addComponent(this.comp);
         String namex = at.getValue(at.getIndex("Name"));
         this.comp.setName(namex);
         this.wholeBuffer.append(namex);
      } else if (lName.equals("NSComponent")) {
         this.propertyID = "NSComponent";
         this.nsComp = new NSComponent();
         this.details.addNSComponent(this.nsComp);
         String namex = at.getValue(at.getIndex("Name"));
         this.nsComp.setName(namex);
      } else if (lName.equals("Properties")) {
         String namex = at.getValue(at.getIndex("Name"));
         String value = at.getValue(at.getIndex("Value"));
         int limit = at.getIndex("Limit");
         String limitValue = null;
         if (limit != -1) {
            limitValue = at.getValue(limit);
         }

         if (this.propertyID.equals("Group")) {
            this.subGroup.setProperty(namex, value);
            this.wholeBuffer.append(namex);
            this.wholeBuffer.append(value);
            if (limitValue != null) {
               this.subGroup.setLimitProperty(namex, limitValue);
               this.wholeBuffer.append(limitValue);
            }
         }

         if (this.propertyID.equals("Component")) {
            this.comp.setProperty(namex, value);
            this.wholeBuffer.append(namex);
            this.wholeBuffer.append(value);
            if (limitValue != null) {
               this.comp.setLimitProperty(namex, limitValue);
               this.wholeBuffer.append(limitValue);
            }
         } else if (this.propertyID.equals("NSComponent")) {
            this.nsComp.setProperty(namex, value);
         }
      } else if (lName.equals("ComboGroup") || lName.equals("RadioGroup") || lName.equals("CheckBoxGroup")) {
         this.group = new Group(lName);
         String namexx = at.getValue(at.getIndex("Name"));
         String defaultGroup = at.getValue(at.getIndex("DefaultGroup"));
         this.wholeBuffer.append(namexx);
         this.wholeBuffer.append(defaultGroup);
         this.group.setName(namexx);
         this.group.setDefaultSubGroupName(defaultGroup);
         if (this.propertyID.equals("Component")) {
            this.previousID = "Component";
            this.comp.addGroup(this.group);
         } else if (this.propertyID.equals("NSComponent")) {
            this.previousID = "NSComponent";
            this.nsComp.addGroup(this.group);
         }
      } else if (lName.equals("Group")) {
         this.propertyID = "Group";
         String namexx = at.getValue(at.getIndex("Name"));
         this.subGroup = new SubGroup();
         this.wholeBuffer.append(namexx);
         this.subGroup.setName(namexx);
         this.group.addSubGroup(this.subGroup);
      } else if (lName.equals("LicenseKey")) {
         this.cDATAID = "LicenseKey";
      }
   }

   @Override
   public void endElement(String uri, String localName, String qName) {
      if (localName.equals("RadioGroup") || localName.equals("CheckBoxGroup") || localName.equals("ComboGroup")) {
         this.propertyID = this.previousID;
      }
   }

   @Override
   public void characters(char[] buf, int offset, int len) throws SAXException {
      String id = new String(buf, offset, len);
      if (!id.trim().equals("") && !id.trim().equals("/>")) {
         if (this.cDATAID.equals("ID")) {
            this.user.addID(id);
            this.wholeBuffer.append(id);
         } else if (this.cDATAID.equals("LicenseKey")) {
            if (this.licenseString == null) {
               this.licenseString = new String(id);
            } else {
               this.licenseString = this.licenseString.concat(id);
            }
         }
      }
   }
}
