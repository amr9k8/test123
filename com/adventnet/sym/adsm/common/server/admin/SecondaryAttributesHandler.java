package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecondaryAttributesHandler {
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
         DataObject obj = CommonUtil.getPersistence().get(sq);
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
         var16.printStackTrace();
      }

      return mailMobAttributes;
   }

   public static JSONObject getAttributeDetails() {
      return getAttributeDetails(null);
   }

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
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPSecondaryAttributes");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               attributes.add((String)r.get("ATTRIBUTE_NAME"));
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return attributes;
   }

   public static ArrayList getAttributes(String domainName) {
      return getAttributes(domainName, null);
   }

   public static ArrayList getAttributes() {
      return getAttributes(null, null);
   }

   public static void setAttributes(Properties prop) {
      try {
         if (!prop.isEmpty()) {
            DataObject obj = CommonUtil.getPersistence().constructDataObject();
            Row r = new Row("SSPSecondaryAttributes");
            r.set("ATTRIBUTE_NAME", (String)prop.get("ATTRIBUTE_NAME"));
            r.set("ORDER_ID", prop.get("ORDER"));
            r.set("DOMAIN_NAME", prop.get("DOMAIN_NAME"));
            r.set("IS_ENABLED", true);
            r.set("IS_PREDEFINED", false);
            r.set("ATTRIBUTE_TYPE", (String)prop.get("ATTRIBUTE_TYPE"));
            obj.addRow(r);
            CommonUtil.getPersistence().add(obj);
            ReportAttributeHandler.updateADSyncObjAttrib((String)prop.get("DOMAIN_NAME"));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Properties getNotificationAttributes(String loginName, String domainName, String attributeType) {
      return com.manageengine.adssp.server.admin.SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName, attributeType);
   }

   public static Properties getNotificationAttributes(String loginName, String domainName) {
      return com.manageengine.adssp.server.admin.SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName, null);
   }

   public static void setAttributeOrder(HttpServletRequest request) {
      try {
         JSONObject json = new JSONObject(request.getParameter("ATTRIBUTE_ORDER"));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPSecondaryAttributes", (Criteria)null);

         for (int i = 1; i <= json.length(); i++) {
            JSONObject jsonObject = (JSONObject)json.get(String.valueOf(i));
            Long uniqueId = Long.parseLong((String)jsonObject.get("ATTRIBUTE_ID"));
            Criteria cri = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), uniqueId, 0);
            Row row = dataObject.getRow("SSPSecondaryAttributes", cri);
            if (row != null) {
               row.set("ORDER_ID", (long)i);
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void toggleAttributeStatus(HttpServletRequest request) {
      try {
         String mailId = request.getParameter("ID");
         Long id = Long.parseLong(mailId);
         String checked = request.getParameter("CHECK");
         Boolean check = Boolean.parseBoolean(checked);
         Criteria c = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), id, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPSecondaryAttributes", c);
         Row r = dataObject.getRow("SSPSecondaryAttributes");
         r.set("IS_ENABLED", check);
         dataObject.updateRow(r);
         CommonUtil.getPersistence().update(dataObject);
         String domainName = getDomainName(id);
         ReportAttributeHandler.updateADSyncObjAttrib(domainName);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void deleteAttribute(Long id) {
      try {
         String domainName = getDomainName(id);
         Criteria c = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), id, 0);
         CommonUtil.getPersistence().delete(c);
         ReportAttributeHandler.updateADSyncObjAttrib(domainName);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static boolean isAttributeAllowedToModify(String domainName, String attributeType, Long attributeId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), attributeId, 1);
         Criteria crit = c.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "DOMAIN_NAME"), domainName, 0));
         Criteria criteria = crit.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_TYPE"), attributeType, 0));
         c = criteria.and(new Criteria(Column.getColumn("SSPSecondaryAttributes", "IS_ENABLED"), true, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPSecondaryAttributes", c);
         if (!dataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return false;
   }

   public static String getDomainName(Long id) {
      String domainName = "";

      try {
         Criteria cr = new Criteria(Column.getColumn("SSPSecondaryAttributes", "ATTRIBUTE_ID"), id, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSecondaryAttributes", cr);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPSecondaryAttributes");
            domainName = (String)r.get("DOMAIN_NAME");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return domainName;
   }
}
