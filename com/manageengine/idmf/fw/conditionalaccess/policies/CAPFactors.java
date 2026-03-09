package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers.CAPFactorAnalyzerInterface;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPFactors {
   private static Logger logger = Logger.getLogger(CAPFactors.class.getName());
   private int policyId;
   private HashMap<Integer, List<CAPFactorAnalyzerInterface>> mappedFactors;

   public CAPFactors(int policyId) {
      this.policyId = policyId;
      this.constructFactorsMap();
   }

   public CAPFactors(int policyId, HashMap<Integer, List<CAPFactorAnalyzerInterface>> mappedFactors) {
      this.policyId = policyId;
      this.mappedFactors = mappedFactors;
   }

   public static List<String> createFactors(Object policyId, DataObject dataObject, JSONObject factorGroups) throws DataAccessException {
      if (factorGroups != null && factorGroups.length() != 0) {
         List<String> enabledFactors = new ArrayList<>();
         Iterator factorGroupsIterator = factorGroups.keys();

         while (factorGroupsIterator.hasNext()) {
            Integer factorId = Integer.parseInt((String)factorGroupsIterator.next());
            JSONObject factorGroup = factorGroups.getJSONObject(factorId.toString());
            JSONArray tags = factorGroup.getJSONArray("TAGS");

            for (int i = 0; i < tags.length(); i++) {
               JSONObject factorTagDetails = tags.getJSONObject(i);
               Object factorTagId = getInstance(factorId, null).createCondition(dataObject, factorTagDetails);
               Row row = new Row("IDMFConditionalAccessPoliciesVsFactors");
               row.set("FACTOR_ID", factorId);
               row.set("FACTOR_TAG_ID", factorTagId);
               row.set("POLICY_ID", policyId);
               boolean isEnabled = factorGroup.optBoolean("IS_ENABLED");
               if (isEnabled) {
                  enabledFactors.add(Integer.toString(factorId));
               }

               row.set("IS_ENABLED", isEnabled);
               dataObject.addRow(row);
            }
         }

         return enabledFactors;
      } else {
         throw new IDMException(IDMErrorCode.INVALID_FACTORS);
      }
   }

   public static JSONObject getFactorDetails(Integer factorId) {
      try {
         return getAvailableFactors().optJSONObject(factorId.toString());
      } catch (Exception var2) {
         logger.log(Level.WARNING, "Exception", (Throwable)var2);
         return null;
      }
   }

   public static JSONObject getAvailableFactors() {
      try {
         JSONObject factorDetails = new JSONObject();
         DataObject dataObject = DBUtil.getDataObject("IDMFConditionalAccessFactors", "IS_ENABLED", true);
         dataObject.sortRows("IDMFConditionalAccessFactors", new SortColumn[]{new SortColumn("IDMFConditionalAccessFactors", "FACTOR_ID", true)});
         if (!dataObject.isEmpty()) {
            Iterator factorsIterator = dataObject.getRows("IDMFConditionalAccessFactors");

            while (factorsIterator.hasNext()) {
               Row factorsRow = (Row)factorsIterator.next();
               Integer factId = (Integer)factorsRow.get("FACTOR_ID");
               factorDetails.put(factId.toString(), com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(factorsRow));
            }
         }

         return factorDetails;
      } catch (Exception var5) {
         logger.log(Level.WARNING, "Exception while fetching available factors", (Throwable)var5);
         return new JSONObject();
      }
   }

   public static String getImplementationClass(int factorId) {
      return getFactorDetails(factorId).optString("IMPL_CLASS");
   }

   public static CAPFactorAnalyzerInterface getInstance(int factorId, Integer factorTagId) {
      return (CAPFactorAnalyzerInterface)CAPUtil.getInstance(getImplementationClass(factorId), new Class[]{Integer.class}, new Object[]{factorTagId});
   }

   public void constructFactorsMap() {
      this.mappedFactors = new HashMap<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFactors", "POLICY_ID"), this.policyId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFactors", "IS_ENABLED"), true, 0));
         DataObject dataObject = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessPoliciesVsFactors", criteria);
         if (!dataObject.isEmpty()) {
            Iterator factorsIterator = dataObject.getRows("IDMFConditionalAccessPoliciesVsFactors");

            while (factorsIterator.hasNext()) {
               Row factorRow = (Row)factorsIterator.next();
               Integer factorId = (Integer)factorRow.get("FACTOR_ID");
               Integer factorTagId = (Integer)factorRow.get("FACTOR_TAG_ID");
               List<CAPFactorAnalyzerInterface> factorGroups = this.mappedFactors.get(factorId);
               if (factorGroups == null) {
                  factorGroups = new ArrayList<>();
                  this.mappedFactors.put(factorId, factorGroups);
               }

               factorGroups.add(getInstance(factorId, factorTagId));
            }
         }
      } catch (Exception var8) {
         logger.log(Level.WARNING, "Exception", (Throwable)var8);
      }
   }

   public JSONObject getFactorsDetail() {
      JSONObject factors = new JSONObject();

      try {
         for (Integer factorId : this.mappedFactors.keySet()) {
            JSONObject factorGroups = new JSONObject();

            for (CAPFactorAnalyzerInterface factorInstance : this.mappedFactors.get(factorId)) {
               factorGroups.put(factorInstance.getFactorTagId().toString(), factorInstance.getConditionDetails());
            }

            factors.put(factorId.toString(), factorGroups);
         }
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Exception", (Throwable)var7);
      }

      return factors;
   }

   public boolean isMatches(String postfixExpresion) {
      return CAPExpressionParser.parsePostfixNotation(postfixExpresion, this.mappedFactors);
   }

   public static JSONObject getFactorsDetailForPolicy(int policyId) {
      JSONObject factorGroups = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFactors", "POLICY_ID"), policyId, 0);
         DataObject dataObject = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessPoliciesVsFactors", criteria);
         JSONObject availableFactors = getAvailableFactors();
         Iterator availableFactorsIterator = availableFactors.keys();

         while (availableFactorsIterator.hasNext()) {
            factorGroups.put(availableFactorsIterator.next().toString(), new JSONObject().put("TAGS", new JSONArray()));
         }

         if (!dataObject.isEmpty()) {
            Iterator factorsIterator = dataObject.getRows("IDMFConditionalAccessPoliciesVsFactors");

            while (factorsIterator.hasNext()) {
               Row factorRow = (Row)factorsIterator.next();
               Integer factorId = (Integer)factorRow.get("FACTOR_ID");
               Integer factorTagId = (Integer)factorRow.get("FACTOR_TAG_ID");
               JSONObject factorGroup = factorGroups.getJSONObject(factorId.toString());
               factorGroup.put("IS_ENABLED", (Boolean)factorRow.get("IS_ENABLED") || factorGroup.optBoolean("IS_ENABLED"));
               factorGroup.getJSONArray("TAGS").put(getInstance(factorId, factorTagId).getConditionDetails());
               factorGroups.put(factorId.toString(), factorGroup);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.WARNING, "Exception", (Throwable)var11);
      }

      return factorGroups;
   }

   public void setUsageStatisticsData(Properties usageProp) {
      try {
         for (Integer factorId : this.mappedFactors.keySet()) {
            for (CAPFactorAnalyzerInterface factorInstance : this.mappedFactors.get(factorId)) {
               factorInstance.setUsageStatisticsData(usageProp);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.WARNING, "Exception", (Throwable)var6);
      }
   }
}
