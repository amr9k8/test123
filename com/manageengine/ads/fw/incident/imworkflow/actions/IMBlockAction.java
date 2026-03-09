package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IMBlockAction {
   protected Long executionId;
   protected String dBlockName;
   public static ADSResourceBundle rb;
   public static String osName = System.getProperty("os.name");
   public static Logger logger = Logger.getLogger("ADSLogger");
   protected JSONObject prerequisiteObject = null;

   public JSONObject checkPrerequisites(JSONObject blockJson) {
      return this.prerequisiteObject;
   }

   protected abstract void execute(HashMap var1, Properties var2);

   public Properties executeBlock(String dBlockName, Long executionId, HashMap inputDetails, Long createdBy) {
      this.dBlockName = dBlockName;
      this.executionId = executionId;
      Properties status = new Properties();

      try {
         rb = I18N.getInstance().getBundle(createdBy);
         if (inputDetails.get("isAuthorised") != null) {
            boolean isAuthorised = (Boolean)inputDetails.get("isAuthorised");
            if (!isAuthorised) {
               status.put("status", "false");
               this.addExecutionAudit(
                  3, rb.handleGetObject("ads.incident_workflow.device_not_authorised", new String[]{(String)inputDetails.get("destinationDevice")})
               );
               return status;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
         return status;
      }

      this.execute(inputDetails, status);
      return status;
   }

   protected void addExecutionAudit(Integer status, String statusMessage) {
      this.addExecutionAudit(status, statusMessage, null);
   }

   protected void addExecutionAudit(Integer status, String statusMessage, JSONObject blockSpecificInputs) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSIMExecutionAudit");
         row.set("EXECUTION_ID", this.executionId);
         row.set("MODIFIED_TIME", System.currentTimeMillis());
         row.set("BLOCK_NAME", this.dBlockName);
         row.set("STATUS", status);
         row.set("STATUS_MSG", statusMessage);
         dataObj.addRow(row);
         if (blockSpecificInputs != null) {
            DataAccess.fillGeneratedValues(dataObj);
            Long executionAuditId = (Long)row.get("AUDIT_ID");
            Iterator it = blockSpecificInputs.keys();

            while (it.hasNext()) {
               String propName = (String)it.next();
               String propValue = (String)blockSpecificInputs.get(propName);
               Row auditPropsRow = new Row("ADSIMExecutionAuditProps");
               auditPropsRow.set("AUDIT_ID", executionAuditId);
               auditPropsRow.set("PROP_NAME", propName);
               auditPropsRow.set("PROP_VALUE", propValue);
               dataObj.addRow(auditPropsRow);
            }
         }

         CommonUtil.getPersistence().add(dataObj);
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }
   }
}
