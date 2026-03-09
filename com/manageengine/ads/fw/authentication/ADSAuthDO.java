package com.manageengine.ads.fw.authentication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSAuthDO {
   public Long pamId = null;
   public String pamName = null;
   public String pamClassName = null;
   public Long pamExecOrder = null;
   public String pamControlFlag = null;
   public String pamRedirectURL = null;
   public String pamConfigURL = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public ADSAuthDO(DataObject dObj) {
      if (!dObj.isEmpty()) {
         try {
            Row pamModuleRow = dObj.getRow("AaaPamModule");
            this.pamId = (Long)pamModuleRow.get("PAMMODULE_ID");
            this.pamName = (String)pamModuleRow.get("NAME");
            this.pamClassName = (String)pamModuleRow.get("CLASSNAME");
            Row pamConf = dObj.getRow("AaaPamConf");
            this.pamExecOrder = (long)((Integer)pamConf.get("EXECORDER")).intValue();
            this.pamControlFlag = (String)pamConf.get("CONTROL_FLAG");
            Row redirectRow = dObj.getRow("AaaPamModuleOption", new Criteria(Column.getColumn("AaaPamModuleOption", "PROP_NAME"), "REDIRECT_URL", 0));
            if (redirectRow != null) {
               this.pamRedirectURL = (String)redirectRow.get("PROP_VALUE");
            }

            Row configRow = dObj.getRow("AaaPamModuleOption", new Criteria(Column.getColumn("AaaPamModuleOption", "PROP_NAME"), "CONFIG_URL", 0));
            if (configRow != null) {
               this.pamConfigURL = (String)configRow.get("PROP_VALUE");
            }
         } catch (Exception var6) {
            logger.log(Level.INFO, "", (Throwable)var6);
         }
      }
   }

   public Long getId() {
      return this.pamId;
   }

   public String getName() {
      return this.pamName;
   }

   public String getClassName() {
      return this.pamClassName;
   }

   public Long getAuthFactor() {
      return this.pamExecOrder;
   }

   public String getControlFlag() {
      return this.pamControlFlag;
   }

   public String getRedirectURL() {
      return this.pamRedirectURL;
   }

   public String getConfigURL() {
      return this.pamConfigURL;
   }
}
