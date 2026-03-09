package com.manageengine.ads.fw.common.adsync.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.adsync.querygenerator.MSSQLQueryGenerator;
import com.manageengine.ads.fw.common.adsync.querygenerator.MySQLQueryGenerator;
import com.manageengine.ads.fw.common.adsync.querygenerator.PostGreSQLQueryGenerator;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryGenerator;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSyncUtil {
   public static ArrayList<String> getAttributeListFromObjectType(String objType) throws DataAccessException {
      ArrayList<String> attrList = new ArrayList<>();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSADSyncObjects"));
      Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objType, 0);
      Join join = new Join(new Table("ADSADSyncObjects"), new Table("ADSADSyncObjAttributes"), new String[]{"OBJECT_ID"}, new String[]{"OBJECT_ID"}, 2);
      selectQuery.addJoin(join);
      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(new Column("ADSADSyncObjects", "OBJECT_ID"));
      selectQuery.addSelectColumn(new Column("ADSADSyncObjAttributes", "OBJECT_ID"));
      selectQuery.addSelectColumn(new Column("ADSADSyncObjAttributes", "ATTRIB_LDAP_NAME"));
      DataObject dobj = CommonUtil.getPersistence().get(selectQuery);
      Iterator it = dobj.getRows("ADSADSyncObjAttributes");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         String attrName = (String)row.get("ATTRIB_LDAP_NAME");
         attrList.add(attrName);
      }

      return attrList;
   }

   public static Criteria getObjectClassCriteria(String objType) throws DataAccessException {
      DataObject dataObject = CommonUtil.getPersistence().get("ADSADObjects", new Criteria(Column.getColumn("ADSADObjects", "OBJECT_CLASS"), objType, 0));
      Row r = dataObject.getFirstRow("ADSADObjects");
      Integer startRange = (Integer)r.get("START_ATTRIB_ID");
      Integer endRange = (Integer)r.get("END_ATTRIB_ID");
      Criteria crit = new Criteria(Column.getColumn("ADSADAttributeDetails", "ATTRIB_ID"), startRange, 4);
      return crit.and(new Criteria(Column.getColumn("ADSADAttributeDetails", "ATTRIB_ID"), endRange, 6));
   }

   public static ArrayList getTableNamesFromAttrList(ArrayList list) {
      ArrayList tableNames = new ArrayList();

      for (Object o : list) {
         Properties attribProp = (Properties)o;
         String tableName = (String)attribProp.get("TABLE_NAME");
         if (!tableNames.contains(tableName)) {
            tableNames.add(tableName);
         }
      }

      return tableNames;
   }

   public static ArrayList getAttributesDetailsFromDB(String objType, ArrayList<String> attrList) throws Exception {
      ArrayList list = new ArrayList();
      Table table = Table.getTable("ADSADAttributeDetails");
      SelectQuery selectQuery = new SelectQueryImpl(table);
      Criteria objCrit = getObjectClassCriteria(objType);
      objCrit = objCrit.and(new Criteria(Column.getColumn("ADSADAttributeDetails", "ATTRIB_LDAP_NAME"), attrList.toArray(), 8));
      selectQuery.addSelectColumn(Column.getColumn("ADSADAttributeDetails", "TABLE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADAttributeDetails", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADAttributeDetails", "ATTRIB_COLUMN_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADAttributeDetails", "ATTRIB_LDAP_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADAttributeDetails", "ATTRIB_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADAttributeDetails", "SYNC_IN_MULTI_DC"));
      selectQuery.setCriteria(objCrit);
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      if (!dataObject.isEmpty()) {
         list = AttributeChangesUtil.getList(
            dataObject, new String[]{"TABLE_NAME", "ATTRIB_COLUMN_NAME", "ATTRIB_LDAP_NAME", "ATTRIB_ID", "SYNC_IN_MULTI_DC"}, "ADSADAttributeDetails"
         );
      }

      return list;
   }

   public static JSONObject getJSON(Properties prop) throws JSONException {
      JSONObject json = new JSONObject();

      for (Object obj : prop.keySet()) {
         JSONArray array = JSONUtil.convertListToJSONArray((ArrayList)prop.get(obj));
         json.put(obj.toString(), array);
      }

      return json;
   }

   public static Object getGuid(Properties prop, String guid) {
      if (!prop.containsKey(guid)) {
         throw new RuntimeException("need guid to process further");
      } else {
         JSONArray array = JSONUtil.convertListToJSONArray((ArrayList)prop.get(guid));
         Object obj = array.length() > 0 ? array.get(0) : null;
         if (obj != null) {
            if (((String)obj).contains("{")) {
               obj = ((String)obj).replaceAll("[{}]", "");
            }

            if (((String)obj).equalsIgnoreCase("")) {
               throw new RuntimeException("guid is empty");
            } else {
               return obj;
            }
         } else {
            throw new RuntimeException("guid is empty");
         }
      }
   }

   public static QueryGenerator getQueryGeneratorClass() {
      String dbName = DBUtilHandler.getDBServerName();
      QueryGenerator queryGenerator = null;
      if (dbName.equalsIgnoreCase("mysql")) {
         queryGenerator = new MySQLQueryGenerator();
      } else if (dbName.equalsIgnoreCase("postgres")) {
         queryGenerator = new PostGreSQLQueryGenerator();
      } else if (dbName.equalsIgnoreCase("mssql")) {
         queryGenerator = new MSSQLQueryGenerator();
      }

      return queryGenerator;
   }
}
