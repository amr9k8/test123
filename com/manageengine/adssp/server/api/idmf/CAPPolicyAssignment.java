package com.manageengine.adssp.server.api.idmf;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.assignments.CAPAssignmentInterface;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureUtil;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CAPPolicyAssignment implements CAPAssignmentInterface {
   Logger logger = Logger.getLogger(CAPPolicyAssignment.class.getName());

   public void storeAssignmentDetails(Object policyId, DataObject dataObject, JSONObject details) throws DataAccessException {
   }

   public boolean isAssigned(int policyId, int featureId, Hashtable subjectDetails) {
      try {
         Object[] userPolicies = (Object[])subjectDetails.get(CAPPolicyAssignment.UI_CONSTANTS.USER_POLICIES.toString());
         if (userPolicies != null && userPolicies.length > 0) {
            Criteria policyCriteria = new Criteria(
               Column.getColumn("SSPCAMappedPolicies", "UNIQUE_ID"), CAPFeatureUtil.getUniqueIdForMappedFeature(policyId, featureId), 0
            );
            policyCriteria = policyCriteria.and(new Criteria(Column.getColumn("SSPCAMappedPolicies", "POLICY_ID"), userPolicies, 8));
            DataObject dataObject = CommonUtil.getPersistenceLite().get("SSPCAMappedPolicies", policyCriteria);
            return !dataObject.isEmpty();
         }
      } catch (Exception var7) {
         this.logger.log(Level.WARNING, "Exception", (Throwable)var7);
      }

      return false;
   }

   public JSONObject getAssignmentDetails(int policyId) {
      return new JSONObject();
   }

   public static enum UI_CONSTANTS {
      USER_POLICIES;
   }
}
