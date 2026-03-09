package com.manageengine.idmf.fw.conditionalaccess.policies.assignments;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPAssignments {
   private static Logger logger = Logger.getLogger(CAPAssignments.class.getName());
   int featureId;
   Object policyId;
   private static JSONArray assignmentTypeDetails;

   public CAPAssignments(int featureId, Object policyId) {
      this.featureId = featureId;
      this.policyId = policyId;
   }

   public static void storeAssignments(Object policyId, DataObject dataObject, JSONObject assignmentDetails) throws DataAccessException {
      JSONArray assignmentTypeDetails = getAvailableAssignmentTypes();

      for (int i = 0; i < assignmentTypeDetails.length(); i++) {
         JSONObject assignmentTypeDetail = assignmentTypeDetails.getJSONObject(i);
         CAPAssignmentInterface assignment = (CAPAssignmentInterface)CAPUtil.getInstance(assignmentTypeDetail.getString("IMPL_CLASS"));
         int assignmentTypeId = assignmentTypeDetail.getInt("ASSIGNMENT_TYPE_ID");
         assignment.storeAssignmentDetails(policyId, dataObject, assignmentDetails.optJSONObject(Integer.toString(assignmentTypeId)));
      }
   }

   public Integer getMatchedAssignmentPriority() {
      try {
         JSONArray assignmentTypeDetails = getAvailableAssignmentTypes();
         if (assignmentTypeDetails.length() == 0) {
            return -1;
         }

         for (int i = 0; i < assignmentTypeDetails.length(); i++) {
            JSONObject assignmentTypeDetail = assignmentTypeDetails.getJSONObject(i);
            CAPAssignmentInterface assignment = (CAPAssignmentInterface)CAPUtil.getInstance(assignmentTypeDetail.getString("IMPL_CLASS"));
            if (assignment.isAssigned((Integer)this.policyId, this.featureId, CAPUtil.getUserDetails())) {
               return assignmentTypeDetail.getInt("PRIORITY");
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception during assignment check : ", (Throwable)var5);
      }

      return null;
   }

   public static JSONObject getAssignmentDetails(int policyId) {
      JSONObject assignmentDetails = new JSONObject();
      JSONArray assignmentTypeDetails = getAvailableAssignmentTypes();

      for (int i = 0; i < assignmentTypeDetails.length(); i++) {
         JSONObject assignmentTypeDetail = assignmentTypeDetails.getJSONObject(i);
         int assignmentId = assignmentTypeDetail.optInt("ASSIGNMENT_TYPE_ID");
         CAPAssignmentInterface assignment = (CAPAssignmentInterface)CAPUtil.getInstance(assignmentTypeDetail.getString("IMPL_CLASS"));
         assignmentDetails.put(Integer.toString(assignmentId), assignment.getAssignmentDetails(policyId));
      }

      return assignmentDetails;
   }

   public static JSONArray getAvailableAssignmentTypes() {
      if (assignmentTypeDetails == null) {
         try {
            assignmentTypeDetails = new JSONArray();
            DataObject assignmentTypesDO = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessAssignmentTypes", (Criteria)null);
            assignmentTypesDO.sortRows(
               "IDMFConditionalAccessAssignmentTypes", new SortColumn[]{new SortColumn("IDMFConditionalAccessAssignmentTypes", "PRIORITY", true)}
            );
            Iterator rowsIterator = assignmentTypesDO.getRows("IDMFConditionalAccessAssignmentTypes");

            while (rowsIterator.hasNext()) {
               JSONObject assignmentTypeDetail = DBUtil.getRowAsJSON((Row)rowsIterator.next());
               assignmentTypeDetails.put(assignmentTypeDetail);
            }
         } catch (Exception var3) {
            logger.log(Level.WARNING, "Exception", (Throwable)var3);
         }
      }

      return assignmentTypeDetails;
   }
}
