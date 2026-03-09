package com.manageengine.ads.fw.common.table.transformer;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;

public class ComplianceUtilHandler {
   private static final ComplianceUtilAdapter COMPLIANCE_ADAPTER;
   private static final Logger LOGGER = Logger.getLogger(ComplianceUtilHandler.class.getName());

   public static Object getCompliancePolicyAction(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws JSONException {
      return COMPLIANCE_ADAPTER.getCompliancePolicyAction(obj, row, additionalArgs);
   }

   static {
      ComplianceUtilAdapter complianceUtilAdapter = null;

      try {
         complianceUtilAdapter = (ComplianceUtilAdapter)ObjectFactory.getInstance().getImpl("COMPLIANCE_IMPL");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while executing static block of ComplianceUtilHandler", (Throwable)var5);
      } finally {
         COMPLIANCE_ADAPTER = complianceUtilAdapter;
      }
   }
}
