package com.manageengine.ads.fw.common.table;

import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.criteria.JSONCriteriaBuilder;
import com.manageengine.ads.fw.common.table.handler.ClientTableDBHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ClientTableDBCriteriaBuilder {
   private static final Logger LOGGER = Logger.getLogger(ClientTableDBCriteriaBuilder.class.getName());

   public static JSONObject getQueryCriteria(JSONCriteriaBuilder cb, JSONArray columnInfoArr) {
      try {
         return processCriteriaBuilder(cb, columnInfoArr);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while getting report criteria", (Throwable)var3);
         return new JSONObject();
      }
   }

   private static JSONObject processCriteriaBuilder(JSONCriteriaBuilder cb, JSONArray columnInfoArr) throws Exception {
      JSONObject critObj = new JSONObject();
      JSONCriteriaBuilder.CriteriaParam criteriaParam = cb.getCriteriaParamObj();
      JSONObject columnObj = null;

      for (int i = 0; i < columnInfoArr.length(); i++) {
         columnObj = columnInfoArr.getJSONObject(i);
         if (columnObj.optString("ALIAS_NAME").equals(criteriaParam.getCriteriaParamFieldName())) {
            break;
         }

         columnObj = null;
      }

      if (columnObj == null) {
         throw new Exception("ColumnObj not found for param field name :: " + criteriaParam.getCriteriaParamFieldName());
      } else {
         Criteria criteria = getCriteriaObject(criteriaParam, columnInfoArr);
         boolean isGroupCriteria = columnObj.optBoolean("IS_GROUP_CRITERIA");
         if (isGroupCriteria) {
            critObj.put("groupByCriteria", criteria);
         } else {
            critObj.put("whereClauseCriteria", criteria);
         }

         if (cb.getList() != null) {
            for (JSONCriteriaBuilder criteriaBuilder : cb.getList()) {
               JSONObject childCritObj = processCriteriaBuilder(criteriaBuilder, columnInfoArr);
               String criteriaType = childCritObj.opt("groupByCriteria") != null ? "groupByCriteria" : "whereClauseCriteria";
               Integer logic = criteriaBuilder.getLogic();
               if (logic == 100) {
                  critObj.put(
                     criteriaType,
                     critObj.opt(criteriaType) == null
                        ? childCritObj.opt(criteriaType)
                        : or((Criteria)critObj.get(criteriaType), (Criteria)childCritObj.opt(criteriaType))
                  );
               }

               if (logic == 111) {
                  critObj.put(
                     criteriaType,
                     critObj.opt(criteriaType) == null
                        ? childCritObj.opt(criteriaType)
                        : and((Criteria)critObj.get(criteriaType), (Criteria)childCritObj.opt(criteriaType))
                  );
               }
            }
         }

         return critObj;
      }
   }

   private static Criteria or(Criteria base, Criteria child) {
      return base.or(child);
   }

   private static Criteria and(Criteria base, Criteria child) {
      return base.and(child);
   }

   private static Criteria getCriteriaObject(JSONCriteriaBuilder.CriteriaParam cb, JSONArray columnInfoArr) throws Exception {
      JSONObject criteriaObj = new JSONObject();
      criteriaObj.put("value", ((Object[])cb.getCriteriaParamValue())[0]);
      criteriaObj.put("fieldName", cb.getCriteriaParamFieldName());
      criteriaObj.put("queryCondition", cb.getCriteriaParamQueryCondition());
      criteriaObj.put("logic", cb.getCriteriaParamLogic());
      criteriaObj.put("fieldType", cb.getCriteriaParamFieldType());
      return ClientTableDBHandler.getCriteriaObject(columnInfoArr, criteriaObj);
   }
}
