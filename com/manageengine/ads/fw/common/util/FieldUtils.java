package com.manageengine.ads.fw.common.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class FieldUtils {
   private static final Logger LOGGER = Logger.getLogger(FieldUtils.class.getName());

   public static JSONArray getAdsTableFields(String tableName, Criteria additionalCriteria) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUIColumnConfigurations"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUIColumnConfigurations", "*"));
      selectQuery.addJoin(
         new Join(Table.getTable("ADSUIColumnConfigurations"), Table.getTable("ADSUITableDetails"), new String[]{"TABLEID"}, new String[]{"TABLEID"}, 2)
      );
      Criteria criteria = new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0);
      if (additionalCriteria != null) {
         criteria = criteria.and(additionalCriteria);
      }

      selectQuery.setCriteria(criteria);
      Iterator it = DBHandler.getPersistenceObject().get(selectQuery).getRows("ADSUIColumnConfigurations");
      JSONArray resultArr = new JSONArray();

      try {
         while (it.hasNext()) {
            Row row = (Row)it.next();
            JSONObject rowObj = JSONUtil.rowToJSON(row);
            resultArr.put(rowObj);
         }
      } catch (JSONException var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting default fields ", (Throwable)var8);
      }

      return resultArr;
   }

   public static JSONArray getADSFields(Criteria criteria) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
      if (criteria != null) {
         selectQuery.setCriteria(criteria);
      }

      Iterator allFieldsIt = DBHandler.getPersistenceObject().get(selectQuery).getRows("ADSFields");
      JSONArray resultArr = new JSONArray();

      try {
         while (allFieldsIt.hasNext()) {
            Row row = (Row)allFieldsIt.next();
            JSONObject rowObj = JSONUtil.rowToJSON(row);
            resultArr.put(rowObj);
         }
      } catch (JSONException var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting all fields from adsfields ", (Throwable)var6);
      }

      return resultArr;
   }

   public static JSONObject getADSComparators(Locale locale) throws Exception {
      JSONObject comparator = new JSONObject();
      ADSResourceBundle adsResourceBundle = null;

      try {
         adsResourceBundle = I18N.getInstance().getBundle(locale);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getting resource bundle : ", (Throwable)var7);
      }

      SelectQueryImpl fieldsQuery = new SelectQueryImpl(new Table("ADSFieldComparators"));
      fieldsQuery.addSelectColumn(Column.getColumn(null, "*"));
      DataObject dobj = DBHandler.getPersistenceObject().get(fieldsQuery);
      Iterator iterator = dobj.getRows("ADSFieldComparators");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         comparator.put(String.valueOf(row.get("COMPARATOR_CLIENT_ID")), adsResourceBundle.getString((String)row.get("COMPARATOR_TEXT")));
      }

      return comparator;
   }

   public static JSONObject getADSFieldDetails(Locale locale) throws DataAccessException, JSONException {
      JSONObject adsFieldDetails = new JSONObject();
      ADSResourceBundle adsResourceBundle = null;

      try {
         adsResourceBundle = I18N.getInstance().getBundle(locale);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in getting resource bundle : ", (Throwable)var15);
      }

      SelectQueryImpl fieldsQuery = new SelectQueryImpl(new Table("ADSFields"));
      fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      fieldsQuery.addJoin(
         new Join("ADSFieldRunTimeTypes", "ADSFieldRunTimeTypeVsComparator", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1)
      );
      fieldsQuery.addJoin(new Join("ADSFieldRunTimeTypeVsComparator", "ADSFieldComparators", new String[]{"COMPARATOR_ID"}, new String[]{"COMPARATOR_ID"}, 1));
      fieldsQuery.addSelectColumn(Column.getColumn(null, "*"));
      DataObject adsFieldTablesDobj = DBHandler.getPersistenceObject().get(fieldsQuery);
      JSONObject comparatorDetails = new JSONObject();
      Iterator iterator = adsFieldTablesDobj.getRows("ADSFieldComparators");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         comparatorDetails.put(
            String.valueOf(row.get("COMPARATOR_ID")),
            new JSONObject().put("value", row.get("COMPARATOR_CLIENT_ID")).put("title", adsResourceBundle.getString((String)row.get("COMPARATOR_TEXT")))
         );
      }

      JSONObject adsFieldRunTimeTypes = new JSONObject();
      Iterator iteratorx = adsFieldTablesDobj.getRows("ADSFieldRunTimeTypes");

      while (iteratorx.hasNext()) {
         Row row = (Row)iteratorx.next();
         JSONObject adsFieldRunTimeTypesValues = new JSONObject();
         adsFieldRunTimeTypesValues.put("id", row.get("RUN_TIME_TYPE_ID"));
         adsFieldRunTimeTypesValues.put("parseType", row.get("RUN_TIME_TYPE_CLIENT_ID"));
         adsFieldRunTimeTypes.put(String.valueOf(row.get("RUN_TIME_TYPE")), adsFieldRunTimeTypesValues);
      }

      JSONObject adsFieldVsType = new JSONObject();
      Iterator iteratorxx = adsFieldTablesDobj.getRows("ADSFields");

      while (iteratorxx.hasNext()) {
         Row row = (Row)iteratorxx.next();
         Long runTimeTypeId = (Long)row.get("RUN_TIME_TYPE_ID");
         Row runTimeType = adsFieldTablesDobj.getRow(
            "ADSFieldRunTimeTypes", new Criteria(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE_ID"), runTimeTypeId, 0)
         );
         JSONObject adsFieldVsTypeValues = new JSONObject();
         adsFieldVsTypeValues.put("id", runTimeTypeId);
         adsFieldVsTypeValues.put("parseType", runTimeType.get("RUN_TIME_TYPE_CLIENT_ID"));
         adsFieldVsType.put(String.valueOf(row.get("NAME")).toUpperCase(), adsFieldVsTypeValues);
      }

      JSONObject adsFieldRunTimeTypesVsComparator = new JSONObject();
      adsFieldTablesDobj.sortRows("ADSFieldComparators", new SortColumn[]{new SortColumn(Column.getColumn("ADSFieldComparators", "ORDER"), true)});
      Iterator iteratorxxx = adsFieldRunTimeTypes.keys();

      while (iteratorxxx.hasNext()) {
         Long adsFieldRunTimeTypeId = adsFieldRunTimeTypes.getJSONObject(String.valueOf(iteratorxxx.next())).getLong("id");
         Iterator adsFieldTypeVsComparatorsIterator = adsFieldTablesDobj.getRows(
            "ADSFieldRunTimeTypeVsComparator", new Criteria(Column.getColumn("ADSFieldRunTimeTypeVsComparator", "RUN_TIME_TYPE_ID"), adsFieldRunTimeTypeId, 0)
         );
         JSONArray options = new JSONArray();

         while (adsFieldTypeVsComparatorsIterator.hasNext()) {
            Row adsFieldTypeVsComparatorsRow = (Row)adsFieldTypeVsComparatorsIterator.next();
            String comparatorUniqueID = String.valueOf(adsFieldTypeVsComparatorsRow.get("COMPARATOR_ID"));
            options.put(comparatorDetails.get(comparatorUniqueID));
         }

         JSONObject optionsObject = new JSONObject();
         optionsObject.put("options", options);
         adsFieldRunTimeTypesVsComparator.put(String.valueOf(adsFieldRunTimeTypeId), optionsObject);
      }

      adsFieldDetails.put("adsFieldRunTimeTypes", adsFieldRunTimeTypes);
      adsFieldDetails.put("adsFieldRunTimeTypesVsComparator", adsFieldRunTimeTypesVsComparator);
      adsFieldDetails.put("adsFieldsVsType", adsFieldVsType);
      return adsFieldDetails;
   }
}
