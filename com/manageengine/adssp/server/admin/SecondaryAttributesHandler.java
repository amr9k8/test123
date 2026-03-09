package com.manageengine.adssp.server.admin;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecondaryAttributesHandler {
   private static Logger logger = Logger.getLogger(SecondaryAttributesHandler.class.getName());
   public static final String SECONDARY_ATTRIB_TABLE = "SSPSecondaryAttributes";
   public static final String DOMAIN_NAME = "DOMAIN_NAME";
   public static final String ATTRIBUTE_ID = "ATTRIBUTE_ID";
   public static final String ATTRIBUTE_NAME = "ATTRIBUTE_NAME";
   public static final String ATTRIBUTE_TYPE = "ATTRIBUTE_TYPE";
   public static final String IS_ENABLED = "IS_ENABLED";
   private static final String ORDER_ID = "ORDER_ID";
   private static final String IS_PREDEFINED = "IS_PREDEFINED";
   public static final ArrayList<String> DEFAULT_ATTRIBUTES = new ArrayList<>(Arrays.asList("mail", "mobile", "otherMobile"));

   public static ArrayList getAttributes(String domainName, String attributeType) {
      ArrayList attributes = new ArrayList();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPSecondaryAttributes"));
         Column column = Column.getColumn("SSPSecondaryAttributes", "ORDER_ID");
         sq.addSelectColumn(Column.getColumn("SSPSecondaryAttributes", "*"));
         Criteria crit = new Criteria(Column.getColumn("SSPSecondaryAttributes", "IS_ENABLED"), true, 0);
         if (domainName != null) {
            crit = crit.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0));
            if (attributeType != null) {
               crit = crit.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_TYPE"), attributeType, 0));
            }
         }

         sq.setCriteria(crit);
         SortColumn sortColumn = new SortColumn(column, true);
         sq.addSortColumn(sortColumn);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPSecondaryAttributes");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               attributes.add((String)r.get("ATTRIBUTE_NAME"));
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in the getAttributes::" + var10.getMessage());
      }

      return attributes;
   }

   public static Properties getNotificationAttributes(String loginName, String domainName, String attributeType) {
      return getNotificationAttributes(loginName, domainName, attributeType, true);
   }

   public static Properties getNotificationAttributes(String loginName, String domainName, String attributeType, boolean validationFilter) {
      Properties notifyProps = new Properties();

      try {
         ArrayList attributes = new ArrayList();
         ArrayList mailAttributes = new ArrayList();
         ArrayList mobileAttributes = new ArrayList();
         if (attributeType == null || "MAIL".equals(attributeType)) {
            mailAttributes = getAttributes(domainName, "MAIL");
            attributes.addAll(mailAttributes);
         }

         if (attributeType == null || "MOBILE".equals(attributeType)) {
            mobileAttributes = getAttributes(domainName, "MOBILE");
            if (attributeType == null) {
               attributes.removeAll(mobileAttributes);
            }

            attributes.addAll(mobileAttributes);
         }

         if (com.manageengine.adssp.server.util.CommonUtil.isADDomain(domainName)) {
            notifyProps = UserUtil.getObjValList(loginName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attributes);
         }

         ArrayList mailIds = new ArrayList();
         ArrayList mobileNumbers = new ArrayList();

         for (int i = 0; i < mailAttributes.size(); i++) {
            String attributeKey = (String)mailAttributes.get(i);
            ArrayList attributeValue = (ArrayList)notifyProps.get(attributeKey);
            if (attributeValue != null) {
               for (int j = 0; j < attributeValue.size(); j++) {
                  String value = (String)attributeValue.get(j);
                  if (!mailIds.contains(value) && (!validationFilter || StringUtil.isValidEmailID(value))) {
                     mailIds.add(value);
                  }
               }
            }
         }

         for (int ix = 0; ix < mobileAttributes.size(); ix++) {
            String attributeKey = (String)mobileAttributes.get(ix);
            ArrayList attributeValue = (ArrayList)notifyProps.get(attributeKey);
            if (attributeValue != null) {
               for (int jx = 0; jx < attributeValue.size(); jx++) {
                  String value = (String)attributeValue.get(jx);
                  if (!mobileNumbers.contains(value) && !value.equals("")) {
                     mobileNumbers.add(value);
                  }
               }
            }
         }

         if (mailIds.size() > 0) {
            notifyProps.put("MAIL_IDS", mailIds);
         }

         if (mobileNumbers.size() > 0) {
            notifyProps.put("MOBILE_NUMBERS", mobileNumbers);
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in the getNotificationAttributes::" + var15.getMessage());
      }

      return notifyProps;
   }

   public static JSONObject getAttributeDetails(String domainName) {
      JSONObject mailMobAttributes = new JSONObject();

      try {
         JSONArray mails = new JSONArray();
         JSONArray mobiles = new JSONArray();
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPSecondaryAttributes"));
         Column column = Column.getColumn("SSPSecondaryAttributes", "ORDER_ID");
         sq.addSelectColumn(Column.getColumn("SSPSecondaryAttributes", "*"));
         sq.setCriteria((Criteria)null);
         if (domainName != null) {
            Criteria criteria = new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0);
            sq.setCriteria(criteria);
         }

         SortColumn sortColumn = new SortColumn(column, true);
         sq.addSortColumn(sortColumn);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPSecondaryAttributes");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String mailOrMobile = (String)r.get("ATTRIBUTE_TYPE");
               if (mailOrMobile.equals("MAIL")) {
                  JSONObject mailAttributes = new JSONObject();

                  for (Object object : r.getColumns()) {
                     String cN = (String)object;
                     Object rowValue = r.get(cN);
                     mailAttributes.put(cN, rowValue);
                  }

                  mails.put(mailAttributes);
               } else {
                  JSONObject mobAttributes = new JSONObject();

                  for (Object object : r.getColumns()) {
                     String cN = (String)object;
                     Object rowValue = r.get(cN);
                     mobAttributes.put(cN, rowValue);
                  }

                  mobiles.put(mobAttributes);
               }
            }

            mailMobAttributes.put("mail", mails);
            mailMobAttributes.put("mobile", mobiles);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, ":: Exception in the getAttributeDetails::" + var16.getMessage());
      }

      return mailMobAttributes;
   }

   public static JSONObject getAttributeDetails() {
      return getAttributeDetails(null);
   }

   public static JSONObject getAttributeDetailsFromDomainList(JSONArray domainList) {
      JSONObject mailAttributes = new JSONObject();

      try {
         for (int i = 0; i < domainList.length(); i++) {
            JSONObject domainProps = (JSONObject)domainList.get(i);
            String domainName = domainProps.optString("DOMAIN_NAME", null);
            JSONObject allAttributes = getAttributeDetails(domainName);
            mailAttributes.put(domainName, allAttributes);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the getAttributeDetailsFromDomainList::" + var6.getMessage());
      }

      return mailAttributes;
   }

   public static JSONObject getAttributeDetailsFromDomainList(List domainList) {
      JSONObject mailAttributes = new JSONObject();

      try {
         for (Object domainObject : domainList) {
            String domainName = (String)domainObject;
            JSONObject allAttributes = getAttributeDetails(domainName);
            mailAttributes.put(domainName, allAttributes);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the getAttributeDetailsFromDomainList::" + var6.getMessage());
      }

      return mailAttributes;
   }

   public static void setMailMobileAttributes(JSONObject mailMobileJsonObject) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Iterator it = mailMobileJsonObject.keys();
         Criteria crit = null;

         while (it.hasNext()) {
            String domainName = it.next().toString();
            JSONObject allAttribs = (JSONObject)mailMobileJsonObject.get(domainName);
            Iterator attributeTypes = allAttribs.keys();

            label39:
            while (true) {
               if (attributeTypes.hasNext()) {
                  Long order = 1L;
                  String attrType = attributeTypes.next().toString();
                  JSONArray attributes = (JSONArray)allAttribs.get(attrType);
                  int i = 0;

                  while (true) {
                     if (i >= attributes.length()) {
                        continue label39;
                     }

                     JSONObject attrJson = attributes.getJSONObject(i);
                     String attrName = (String)attrJson.get("ATTRIBUTE_NAME");
                     Row secAttrRow = new Row("SSPSecondaryAttributes");
                     secAttrRow.set("ATTRIBUTE_NAME", attrName);
                     Long var14 = order;
                     order = order + 1L;
                     secAttrRow.set("ORDER_ID", var14);
                     secAttrRow.set("DOMAIN_NAME", domainName);
                     secAttrRow.set("IS_ENABLED", (Boolean)attrJson.get("IS_ENABLED"));
                     secAttrRow.set("ATTRIBUTE_TYPE", attrType.toUpperCase());
                     if (DEFAULT_ATTRIBUTES.contains(attrName)) {
                        secAttrRow.set("IS_PREDEFINED", true);
                     } else {
                        secAttrRow.set("IS_PREDEFINED", false);
                     }

                     dataObject.addRow(secAttrRow);
                     i++;
                  }
               }

               crit = crit != null
                  ? crit.or(new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0))
                  : new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0);
               break;
            }
         }

         DBUtil.delete(crit);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception in setMailMobileAttributes : " + var16.getMessage(), (Throwable)var16);
      }
   }

   public static void setMailMobileAttributes(JSONObject mailMobileJsonObject, JSONArray changedDomains, JSONObject status) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Iterator it = mailMobileJsonObject.keys();
         Criteria crit = null;

         while (it.hasNext()) {
            int defaultAttrCount = 0;
            String domainName = it.next().toString();
            if (!ADSSPRoleHandler.isOperationAllowed(domainName)) {
               Credential userCredential = AuthUtil.getUserCredential();
               status.put("eSTATUS", "adssp.admin.server.save_error");
               throw new Exception(
                  "The Technician with name: "
                     + userCredential.getLoginName()
                     + " from the domain: "
                     + userCredential.getDomainName()
                     + " is trying to modify the values in the domain: "
                     + domainName
               );
            }

            JSONObject allAttribs = (JSONObject)mailMobileJsonObject.get(domainName);
            Iterator attributeTypes = allAttribs.keys();

            label58:
            while (true) {
               if (attributeTypes.hasNext()) {
                  Long order = 1L;
                  String attrType = attributeTypes.next().toString();
                  JSONArray attributes = (JSONArray)allAttribs.get(attrType);
                  int i = 0;

                  while (true) {
                     if (i >= attributes.length()) {
                        continue label58;
                     }

                     if (getEnabledAttributeCount(attributes) < 1) {
                        status.put("eSTATUS", "adssp.admin.server.one_attr_sel");
                        throw new ADSSPException("adssp.admin.server.one_attr_sel");
                     }

                     JSONObject attrJson = attributes.getJSONObject(i);
                     String attrName = (String)attrJson.get("ATTRIBUTE_NAME");
                     Row secAttrRow = new Row("SSPSecondaryAttributes");
                     secAttrRow.set("ATTRIBUTE_NAME", attrName);
                     Long var17 = order;
                     order = order + 1L;
                     secAttrRow.set("ORDER_ID", var17);
                     secAttrRow.set("DOMAIN_NAME", domainName);
                     secAttrRow.set("IS_ENABLED", (Boolean)attrJson.get("IS_ENABLED"));
                     secAttrRow.set("ATTRIBUTE_TYPE", attrType.toUpperCase());
                     if (DEFAULT_ATTRIBUTES.contains(attrName)) {
                        defaultAttrCount++;
                        secAttrRow.set("IS_PREDEFINED", true);
                     } else {
                        secAttrRow.set("IS_PREDEFINED", false);
                     }

                     dataObject.addRow(secAttrRow);
                     i++;
                  }
               }

               if (DEFAULT_ATTRIBUTES.size() != defaultAttrCount) {
                  status.put("eSTATUS", "adssp.common.text.unexpected_error");
                  throw new Exception("Default attributes missing in attribute list");
               }

               crit = crit != null
                  ? crit.or(new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0))
                  : new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0);
               break;
            }
         }

         DBUtil.delete(crit);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);

         for (int i = 0; i < changedDomains.length(); i++) {
            String domainName = changedDomains.get(i).toString();
            logger.log(Level.INFO, "domainName" + domainName);
            ReportAttributeHandler.updateADSyncObjAttrib(domainName);
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "Exception in setMailMobileAttributes : " + var19.getMessage(), (Throwable)var19);
      }
   }

   private static int getEnabledAttributeCount(JSONArray attributes) {
      int enabledCount = 0;

      for (int i = 0; i < attributes.length(); i++) {
         JSONObject attrJson = attributes.getJSONObject(i);
         String attrName = (String)attrJson.get("ATTRIBUTE_NAME");
         enabledCount += attrJson.get("IS_ENABLED") != null && attrJson.getBoolean("IS_ENABLED") ? 1 : 0;
      }

      return enabledCount;
   }

   public static void setAttributeOrder(JSONArray json, String domainName) throws Exception {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("SSPSecondaryAttributes", new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0));

         for (int i = 0; i < json.length(); i++) {
            JSONObject jsonObject = (JSONObject)json.get(i);
            Long uniqueId = jsonObject.optLong("ATTRIBUTE_ID");
            Criteria criteria = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), uniqueId, 0);
            Row row = dataObject.getRow("SSPSecondaryAttributes", criteria);
            if (row != null) {
               row.set("ORDER_ID", (long)(i + 1));
               dataObject.updateRow(row);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the setAttributeOrder::" + var8.getMessage());
         throw new Exception(var8.getMessage());
      }
   }

   public static void toggleAttributeStatus(String attrId, Boolean isEnabled, String domainName, String type) throws Exception {
      try {
         Long id = Long.parseLong(attrId);
         if (!isEnabled && getEnabledAttributeCount(domainName, type) < 2) {
            throw new ADSSPException("adssp.admin.server.one_attr_sel");
         } else {
            Criteria criteria = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), id, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0));
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPSecondaryAttributes", criteria);
            Row r = dataObject.getRow("SSPSecondaryAttributes");
            r.set("IS_ENABLED", isEnabled);
            dataObject.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
            ReportAttributeHandler.updateADSyncObjAttrib(domainName);
         }
      } catch (ADSSPException var8) {
         logger.log(Level.SEVERE, ":: Exception in the setAttributeOrder::" + var8.getMessage());
         throw new ADSSPException(var8.getMessage());
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in the setAttributeOrder::" + var9.getMessage());
         throw new Exception(var9.getMessage());
      }
   }

   public static void deleteAttribute(Long id, String domainName) throws Exception {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), id, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "IS_PREDEFINED"), false, 0));
         DBUtil.delete(criteria);
         ReportAttributeHandler.updateADSyncObjAttrib(domainName);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in deleteAttribute : " + var3.getMessage(), (Throwable)var3);
         throw new Exception(var3.getMessage());
      }
   }

   public static void addAttribute(String domainName, String attrib_type, String attrib_name) {
      try {
         JSONObject json = getAttributeDetails(domainName);
         Boolean unique = true;
         Long Order;
         if ("MAIL".equals(attrib_type)) {
            JSONArray secondaryMailAttribute = (JSONArray)json.get("mail");
            ArrayList Ordered = new ArrayList();

            for (int i = 0; i < secondaryMailAttribute.length(); i++) {
               JSONObject allMails = (JSONObject)secondaryMailAttribute.get(i);
               Ordered.add(allMails.get("ORDER_ID"));
               if (attrib_name.equalsIgnoreCase((String)allMails.get("ATTRIBUTE_NAME"))) {
                  unique = false;
               }
            }

            Collections.sort(Ordered);
            if (Ordered.size() != 0) {
               Order = (Long)Ordered.get(Ordered.size() - 1);
            } else {
               Order = 0L;
            }

            Order = Order + 1L;
         } else {
            JSONArray secondaryMobAttribute = (JSONArray)json.get("mobile");
            ArrayList OrderedMob = new ArrayList();

            for (int ix = 0; ix < secondaryMobAttribute.length(); ix++) {
               JSONObject allMobiles = (JSONObject)secondaryMobAttribute.get(ix);
               OrderedMob.add(allMobiles.get("ORDER_ID"));
               if (attrib_name.equalsIgnoreCase((String)allMobiles.get("ATTRIBUTE_NAME"))) {
                  unique = false;
               }
            }

            Collections.sort(OrderedMob);
            if (OrderedMob.size() != 0) {
               Order = (Long)OrderedMob.get(OrderedMob.size() - 1);
            } else {
               Order = 0L;
            }

            Order = Order + 1L;
         }

         if (unique) {
            DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            Row r = new Row("SSPSecondaryAttributes");
            r.set("ATTRIBUTE_NAME", attrib_name);
            r.set("ORDER_ID", Order);
            r.set("DOMAIN_NAME", domainName);
            r.set("IS_ENABLED", true);
            r.set("IS_PREDEFINED", false);
            r.set("ATTRIBUTE_TYPE", attrib_type);
            obj.addRow(r);
            CommonUtil.getPersistence(new boolean[0]).add(obj);
            ReportAttributeHandler.updateADSyncObjAttrib(domainName);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in the addAttribute::" + var10.getMessage());
      }
   }

   public static boolean isAttributeAllowedToModify(String domainName, String attributeType, Long attributeId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), attributeId, 1);
         Criteria crit = c.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0));
         Criteria criteria = crit.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_TYPE"), attributeType, 0));
         c = criteria.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "IS_ENABLED"), true, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPSecondaryAttributes", c);
         if (!dataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in the isAttributeAllowedToModify::" + var7.getMessage());
      }

      return false;
   }

   public static String getDomainName(Long id) {
      Criteria cr = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), id, 0);
      return (String)DBUtil.getColumnValue("SSPSecondaryAttributes", "DOMAIN_NAME", cr);
   }

   public static int getEnabledAttributeCount(String domainName, String type) {
      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("SSPSecondaryAttributes"));
         Criteria criteria = new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_TYPE"), type, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "IS_ENABLED"), true, 0));
         selectQuery.setCriteria(criteria);
         return DBUtil.getCount(selectQuery);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in the getEnabledAttributeCount::" + var4.getMessage());
         return 0;
      }
   }
}
