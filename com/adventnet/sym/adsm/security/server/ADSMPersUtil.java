package com.adventnet.sym.adsm.security.server;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ADSMPersUtil {
   private static Logger logger = Logger.getLogger(ADSMPersUtil.class.getName());

   private ADSMPersUtil() {
   }

   public static String getServiceName(String loginName) throws Exception {
      try {
         List tables = new ArrayList();
         tables.add("AaaLogin");
         tables.add("AaaUser");
         tables.add("AaaAccount");
         tables.add("AaaService");
         SelectQuery query = QueryConstructor.get(tables, new Criteria(new Column("AaaLogin", "NAME"), loginName, 0, false));
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         return (String)dataObject.getFirstValue("AaaService", "NAME");
      } catch (Exception var5) {
         logger.log(Level.WARNING, "Exception while getting serviceName for loginName: " + loginName, (Throwable)var5);
         throw new Exception("Exception while getting serviceName");
      }
   }

   @Deprecated
   public static String getEncryptedKeyStorePassword() {
      return ADSSPPersUtil.getEncryptedKeyStorePassword();
   }

   @Deprecated
   public static void setEncryptedKeyStorePassword(String keystorePassword) {
      ADSSPPersUtil.setEncryptedKeyStorePassword(keystorePassword);
   }

   @Deprecated
   public static String getSyMParameter(String paramKey) {
      return ADSSPPersUtil.getSyMParameter(paramKey);
   }

   @Deprecated
   public static void updateSyMParameter(String paramName, String paramValue) {
      ADSSPPersUtil.updateSyMParameter(paramName, paramValue);
   }

   @Deprecated
   public static Properties getMailServerSettings() {
      return ServerUtil.getMailServerSettings();
   }

   public static Properties getLanguageSettings() throws Exception {
      Properties langSettings = new Properties();

      try {
         logger.log(Level.INFO, "getting language settings");
         DataObject DO = CommonUtil.getPersistence().get("ADSMLanguageSettings", (Row)null);
         if (!DO.isEmpty()) {
            Row row = DO.getRow("ADSMLanguageSettings");
            String language = (String)row.get("Language_Country");
            String lcid = ((Long)row.get("LocaleID")).toString();
            langSettings.put("language", language);
            langSettings.put("lcid", lcid);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the getLanguageSettings::" + var5.getMessage(), (Throwable)var5);
      }

      return langSettings;
   }

   public static void changeLanguageSettings(String language) throws Exception {
      if (language != null && !language.equalsIgnoreCase("System_Default")) {
         try {
            logger.log(Level.INFO, "changing languagesettings with configured lcid: " + language);
            if (language.contains("-")) {
               int pos = language.indexOf(45);
               String lang = language.substring(0, pos);
               String reg = language.substring(pos + 1, language.length());
               logger.log(Level.INFO, "language settings are lang: " + lang + "reg" + reg);
               String langid = getlanguageid("ADSMPrimaryLanguageList", lang);
               String regid = getlanguageid("ADSMSubLanguageList", reg);
               logger.log(Level.INFO, "language settings ids are : " + langid + "reg" + regid);
               logger.log(Level.INFO, "converting language settings ids to integer: " + Integer.parseInt(langid, 16) + "reg" + Integer.parseInt(regid, 16));
               long lcid = ADHandler.getLocaleID(Integer.parseInt(langid, 16), Integer.parseInt(regid, 16));
               logger.log(Level.INFO, "the lcid is : " + lcid);
               setlocaleid(language, lcid);
            } else {
               String langregid = getlanguageid("ADSMPrimaryLanguageList", language);
               logger.log(Level.INFO, "language settings ids are : " + langregid);
               logger.log(Level.INFO, "converting language settings ids to integer: " + Integer.parseInt(langregid, 16));
               long langreglcid = ADHandler.getLocaleID(Integer.parseInt(langregid, 16), 1);
               logger.log(Level.INFO, "the lcid is : " + langreglcid);
               setlocaleid(language, langreglcid);
            }
         } catch (Exception var8) {
            logger.log(Level.SEVERE, "caught exception while changing language settings: " + language, (Throwable)var8);
         }
      } else {
         logger.log(Level.INFO, "changing languagesettings with default lcid");
         long defaultlcid = getSystemDefaultLocaleID();
         setlocaleid("System_Default", defaultlcid);
      }
   }

   public static long getSystemDefaultLocaleID() {
      long lcid = 0L;

      try {
         lcid = ADHandler.getLocaleID(0, 0);
         logger.log(Level.INFO, "the system default lcid is : " + lcid);
         return lcid;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the getSystemDefaultLocaleID:: " + var3.getMessage(), (Throwable)var3);
         return lcid;
      }
   }

   public static String getlanguageid(String tablename, String key) {
      String paramvalue = null;

      try {
         Column col = new Column(tablename, "language");
         Criteria criteria = new Criteria(col, key, 0);
         DataObject sharefolderdo = CommonUtil.getPersistence().get(tablename, criteria);
         if (sharefolderdo.isEmpty()) {
            return null;
         }

         Row sfrow = sharefolderdo.getFirstRow(tablename);
         paramvalue = (String)sfrow.get("id");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in the getlanguageid:: " + var7.getMessage(), (Throwable)var7);
      }

      return paramvalue;
   }

   public static void setlocaleid(String key, long value) {
      try {
         logger.log(Level.INFO, "starts updating the language in db");
         Criteria criteria = null;
         DataObject dataobj = CommonUtil.getPersistence().get("ADSMLanguageSettings", criteria);
         if (!dataobj.isEmpty()) {
            logger.log(Level.INFO, "the table adsmlanguagesettings is not empty");
            Criteria crit = null;
            dataobj.deleteRows("ADSMLanguageSettings", crit);
            CommonUtil.getPersistence().update(dataobj);
         }

         Row r = new Row("ADSMLanguageSettings");
         r.set("Language_Country", key);
         r.set("LocaleID", value);
         dataobj.addRow(r);
         CommonUtil.getPersistence().add(dataobj);
         logger.log(Level.INFO, "starts updating the language in db22");
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the setlocaleid:: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static String checkLDAPSSL() throws Exception {
      return ADSSPPersUtil.checkLDAPSSL();
   }

   public static boolean checkSSL() throws Exception {
      boolean isEnable = false;
      String ssl = null;

      try {
         ssl = getSyMParameter("SSL");
         if (ssl == null) {
            ssl = "false";
            updateSyMParameter("SSL", ssl);
         }

         if (ssl.equalsIgnoreCase("true")) {
            isEnable = true;
         }

         return isEnable;
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Caught exception while checking ssl. ", (Throwable)var3);
         throw var3;
      }
   }

   public static void writeToFile2(Element rootElement, String fileName) {
      ADSSPPersUtil.writeToFile2(rootElement, fileName);
   }

   public static void updateUrlDefinition(JSONObject allURLProps) throws Exception {
      try {
         logger.log(Level.INFO, "Security XML Changes starts");
         String fileName = "../webapps/adssp/WEB-INF/security/security.xml";
         Element rootElement = null;
         boolean check = false;
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         File logFile = new File(fileName);
         Document document = factory.newDocumentBuilder().parse(logFile);
         rootElement = document.getDocumentElement();
         logger.log(Level.INFO, " Element Name:" + rootElement.getTagName());
         NodeList childNodelist = rootElement.getChildNodes();
         int childNodelistlength = childNodelist.getLength();
         logger.log(Level.INFO, "ChildNodelist    :" + childNodelist);
         logger.log(Level.INFO, "ChildNodelist length  :" + childNodelistlength);

         for (int i = 0; i < childNodelistlength; i++) {
            Node childNode = childNodelist.item(i);
            String childNodeName = childNode.getNodeName();
            if (!childNodeName.equalsIgnoreCase("urls")) {
               logger.log(Level.INFO, "No such URLS node found");
            } else {
               NodeList urlsChildNodeList = ((Element)childNode).getElementsByTagName("url");
               int urlsChildNodeListLength = urlsChildNodeList.getLength();
               logger.log(Level.INFO, "urlsChildNodeList     :" + urlsChildNodeList);
               logger.log(Level.INFO, "urlsChildNodeList Length  :" + urlsChildNodeListLength);

               for (int j = 0; j < urlsChildNodeListLength; j++) {
                  Node urlChildNode = urlsChildNodeList.item(j);
                  String urlChildNodeValue = ((Element)urlChildNode).getAttribute("path");
                  if (allURLProps.has(urlChildNodeValue)) {
                     JSONObject urlProps = allURLProps.getJSONObject(urlChildNodeValue);
                     NodeList subChildNodeList = ((Element)urlChildNode).getElementsByTagName(urlProps.optString("CHILD_NODE_NAME", null));
                     int subChildNodeListLength = urlsChildNodeList.getLength();
                     logger.log(Level.INFO, "subChildNodeList     :" + subChildNodeList);
                     logger.log(Level.INFO, "subChildNodeList Length  :" + subChildNodeListLength);

                     for (int k = 0; k < subChildNodeListLength; k++) {
                        logger.log(Level.INFO, "Inside File node");
                        Node subChildNode = subChildNodeList.item(k);
                        String subChildNodeValue = ((Element)subChildNode).getAttribute("name");
                        if (subChildNodeValue.equalsIgnoreCase(urlProps.optString("CHILD_NODE_VALUE", null))) {
                           check = true;
                           ((Element)subChildNode)
                              .setAttribute(urlProps.optString("CHILD_NODE_PROP_NAME", null), urlProps.optString("CHILD_NODE_PROP_VALUE", null));
                           logger.log(Level.INFO, "Updated SUB Child value @ subChildNodeValue :: " + subChildNodeValue);
                           break;
                        }

                        logger.log(Level.INFO, "No such sub node found");
                     }
                  }
               }
            }
         }

         if (check) {
            writeToFile2(rootElement, fileName);
         }

         logger.log(Level.INFO, "Security Upload photo format updated..");
      } catch (Exception var23) {
         logger.log(Level.SEVERE, ":: Exception in the updateUrlDefinition:: " + var23.getMessage(), (Throwable)var23);
      }
   }

   public static void updateUDEnableSettings(String enableStatus) {
      String tableName = "SystemUtility";

      try {
         DataObject dObj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            row.set("USER_DISCLAIMER_ENABLE_STATUS", enableStatus);
            dObj.updateRow(row);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static Hashtable getUserDisclaimerSettings() {
      Hashtable userDisclaimerDetails = new Hashtable();
      String tableName = "SystemUtility";

      try {
         DataObject dObj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            userDisclaimerDetails.put("USER_DISCLAIMER_ENABLE_STATUS", (String)row.get("USER_DISCLAIMER_ENABLE_STATUS"));
            userDisclaimerDetails.put("USER_DISCLAIMER_TITLE", (String)row.get("USER_DISCLAIMER_TITLE"));
            userDisclaimerDetails.put(
               "USER_DISCLAIMER_CONTENT", com.manageengine.adssp.server.util.CommonUtil.removeUnsafeScripts((String)row.get("USER_DISCLAIMER_CONTENT"))
            );
            userDisclaimerDetails.put("USER_DISCLAIMER_CHKBOX_CONTENT", (String)row.get("USER_DISCLAIMER_CHKBOX_CONTENT"));
            userDisclaimerDetails.put("USER_DISCLAIMER_AGREE_CHKBOX", (String)row.get("USER_DISCLAIMER_AGREE_CHKBOX"));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return userDisclaimerDetails;
   }
}
