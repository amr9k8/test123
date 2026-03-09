package com.manageengine.idmf.fw.conditionalaccess.policies.features;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessPolicy;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPFeatureUtil {
   private static Logger logger = Logger.getLogger(CAPFeatureUtil.class.getName());

   public static JSONObject getFeatureTypeDetails() throws DataAccessException {
      JSONObject featureTypeDetails = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessFeatureTypes", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator rows = dataObject.getRows("IDMFConditionalAccessFeatureTypes");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               featureTypeDetails.put(row.get("FEATURE_TYPE_ID").toString(), DBUtil.getRowAsJSON(row));
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return featureTypeDetails;
   }

   public static Integer getFeatureType(int featureId) throws DataAccessException {
      Row row = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFConditionalAccessFeatures", "FEATURE_ID", featureId);
      return row != null ? (Integer)row.get("FEATURE_TYPE_ID") : null;
   }

   public static Integer getFeatureId(HttpServletRequest request) {
      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("IDMFConditionalAccessFeaturesURL"));
         sq.addSelectColumn(new Column("IDMFConditionalAccessFeaturesURL", "*"));
         Join featureIdJoin = new Join(
            "IDMFConditionalAccessFeaturesURL", "IDMFConditionalAccessPoliciesVsFeatures", new String[]{"FEATURE_ID"}, new String[]{"FEATURE_ID"}, 2
         );
         Criteria featureEnableCrit = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "IS_ENABLED"), true, 0);
         sq.setCriteria(featureEnableCrit);
         sq.addJoin(featureIdJoin);
         sq.setDistinct(true);
         DataObject dataObject = CommonUtil.getPersistenceLite().get(sq);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("IDMFConditionalAccessFeaturesURL");
            String urlPattern = (String)row.get("URL");
            String methodTypePattern = (String)row.get("METHOD_TYPE");
            String reqURI = request.getRequestURI();
            String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
            reqURI = reqURI.replace(contextPath, "");
            reqURI = reqURI.replace("//", "/");
            if (SecurityUtil.isMatches(urlPattern, reqURI) && SecurityUtil.isMatches(methodTypePattern, request.getMethod())) {
               return (Integer)row.get("FEATURE_ID");
            }
         }
      } catch (Exception var10) {
         logger.log(Level.WARNING, "Exception", (Throwable)var10);
      }

      return null;
   }

   public static Integer getFeatureId(String featureName) {
      try {
         Row row = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFConditionalAccessFeatures", "FEATURE_NAME", featureName);
         if (row != null) {
            return (Integer)row.get("FEATURE_ID");
         }
      } catch (Exception var2) {
         logger.log(Level.WARNING, "Exception", (Throwable)var2);
      }

      return null;
   }

   public static String getFeatureName(int featureId) {
      try {
         Row row = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFConditionalAccessFeatures", "FEATURE_ID", featureId);
         if (row != null) {
            return (String)row.get("FEATURE_NAME");
         }
      } catch (Exception var2) {
         logger.log(Level.WARNING, "Exception", (Throwable)var2);
      }

      return null;
   }

   public static CAPFeatureAnalyzer getFeatureHandler(Object policyId, int featureId) throws DataAccessException {
      return (CAPFeatureAnalyzer)CAPUtil.getInstance(getImplementationClass(featureId), new Class[]{Object.class, int.class}, new Object[]{policyId, featureId});
   }

   public static void storeFeatures(Object policyId, DataObject dataObject, JSONObject featureDetails) throws Exception {
      Iterator featuresIterator = featureDetails.keys();

      while (featuresIterator.hasNext()) {
         int featureId = Integer.parseInt(featuresIterator.next().toString());
         JSONObject featureDetail = featureDetails.getJSONObject(Integer.toString(featureId));
         getFeatureHandler(policyId, featureId).storeFeatureDetails(dataObject, featureDetail);
      }
   }

   public static String getImplementationClass(int featureId) throws DataAccessException {
      return getFeatureTypeDetails().getJSONObject(getFeatureType(featureId).toString()).getString("IMPL_CLASS");
   }

   public static JSONArray getAllFeatures() {
      JSONArray featureDetails = new JSONArray();

      try {
         DataObject dataObject = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessFeatures", (Criteria)null);
         Iterator rowsIterator = dataObject.getRows("IDMFConditionalAccessFeatures");

         while (rowsIterator.hasNext()) {
            Row featureRow = (Row)rowsIterator.next();
            JSONObject featureDetail = DBUtil.getRowAsJSON(featureRow);
            featureDetail.put("CONFIG_DETAILS", getFeatureHandler(null, featureDetail.optInt("FEATURE_ID")).getConfigurationDetails());
            featureDetails.put(featureDetail);
         }
      } catch (Exception var5) {
         logger.log(Level.WARNING, "Exception", (Throwable)var5);
      }

      return featureDetails;
   }

   public static JSONObject getFeatureDetails(int policyId) {
      JSONObject featureDetails = new JSONObject();

      try {
         Criteria featuresCriteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "POLICY_ID"), policyId, 0);
         DataObject dataObject = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessPoliciesVsFeatures", featuresCriteria);
         Iterator rowsIterator = dataObject.getRows("IDMFConditionalAccessPoliciesVsFeatures");
         boolean isAssigned = false;

         while (rowsIterator.hasNext()) {
            Row featureRow = (Row)rowsIterator.next();
            JSONObject featureDetail = DBUtil.getRowAsJSON(featureRow);
            JSONObject featureBehaviour = getFeatureHandler(null, featureDetail.optInt("FEATURE_ID")).getFeatureBehaviour(featureRow);
            featureDetail.put("FEATURE_BEHAVIOUR", featureBehaviour.length() > 0 ? featureBehaviour : new JSONObject().put("IS_ALLOW", true));
            Integer featureId = featureDetail.optInt("FEATURE_ID");
            featureDetail.put("FEATURE_NAME", getFeatureName(featureId));
            if (!isAssigned && featureDetail.optBoolean("IS_ENABLED")) {
               isAssigned = true;
            }

            featureDetails.put(featureId.toString(), featureDetail);
         }

         try {
            JSONArray features = getAllFeatures();

            for (int i = 0; i < features.length(); i++) {
               String featureId = features.optJSONObject(i).optString("FEATURE_ID");
               if (featureDetails.opt(featureId) == null) {
                  JSONObject featureDetail = new JSONObject();
                  featureDetail.put("IS_ENABLED", false);
                  featureDetail.put("FEATURE_BEHAVIOUR", new JSONObject().put("IS_ALLOW", true));
                  featureDetails.put(featureId, featureDetail);
               }
            }
         } catch (Exception var10) {
            var10.printStackTrace();
         }

         featureDetails.put(ConditionalAccessPolicy.UI_CONSTANTS.IS_ASSIGNED.toString(), isAssigned);
      } catch (Exception var11) {
         logger.log(Level.WARNING, "Exception", (Throwable)var11);
      }

      return featureDetails;
   }

   public static void setUsageStatisticsData(int policyId, Properties usageProp) {
      try {
         Criteria featuresCriteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "POLICY_ID"), policyId, 0);
         featuresCriteria = featuresCriteria.and(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "IS_ENABLED"), true, 0));
         DataObject dataObject = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessPoliciesVsFeatures", featuresCriteria);
         Iterator rowsIterator = dataObject.getRows("IDMFConditionalAccessPoliciesVsFeatures");

         while (rowsIterator.hasNext()) {
            Row featureRow = (Row)rowsIterator.next();
            JSONObject featureDetail = DBUtil.getRowAsJSON(featureRow);
            CAPFeatureAnalyzer featureAnalyzer = getFeatureHandler(policyId, featureDetail.optInt("FEATURE_ID"));
            featureAnalyzer.setUsageStatisticsData(usageProp);
         }
      } catch (Exception var8) {
         logger.log(Level.WARNING, "Exception", (Throwable)var8);
      }
   }

   public static Object getUniqueIdForMappedFeature(int policyId, int featureId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "POLICY_ID"), policyId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "FEATURE_ID"), featureId, 0));
         Row row = com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFConditionalAccessPoliciesVsFeatures", criteria);
         if (row != null) {
            return row.get("UNIQUE_ID");
         }
      } catch (Exception var4) {
         logger.log(Level.WARNING, "Exception", (Throwable)var4);
      }

      return null;
   }
}
