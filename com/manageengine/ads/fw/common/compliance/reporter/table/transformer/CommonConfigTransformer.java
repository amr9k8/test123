package com.manageengine.ads.fw.common.compliance.reporter.table.transformer;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class CommonConfigTransformer {
   private static final Logger LOGGER = Logger.getLogger(CommonConfigTransformer.class.getName());

   public Object getCompliancePolicyAction(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws JSONException {
      ResponseBuilder builder = new ResponseBuilder();
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      boolean isPredefined = (Boolean)row.get(defaultArgs[0]);
      boolean isExtension = false;

      try {
         if (ObjectFactory.getInstance().getFeatureAdapter().isEnabled("EXTENSION")) {
            isExtension = row.get(Column.getColumn("FwInstalledExtensions", "UID")) != null;
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getting extension enabled", (Throwable)var9);
      }

      JSONObject policyJSON = new JSONObject();
      policyJSON.put("LAYOUT_NAME_KEY", row.get(Column.getColumn("ADSLayout", "LAYOUT_NAME")));
      builder.addKeyPair(
         "EDIT_ENABLED",
         !(Boolean)row.get(Column.getColumn("CompliancePolicy", "IS_SECURITY_POSTURE")) || !ComplianceHandler.isSecurityPostureRestricted(policyJSON)
      );
      builder.addKeyPair("DELETE_ENABLED", !isPredefined || isExtension);
      return builder.getResponseJson();
   }

   public JSONObject getPolicyCreatedByData(Object object, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      return ComplianceHandler.getPolicyCreatedByData(object, row, additionalArgs);
   }
}
