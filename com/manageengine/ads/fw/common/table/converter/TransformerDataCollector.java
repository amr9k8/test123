package com.manageengine.ads.fw.common.table.converter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TransformerDataCollector implements Serializable {
   private String className = null;
   private String methodName = null;
   protected Object[] transFormerDefaultArguments = null;
   private static final Logger LOGGER = Logger.getLogger(TransformerDataCollector.class.getName());

   protected TransformerDataCollector(Long transformId) throws BaseStatusCode {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSUIColumnTransformConfigurations", "TRANSFORM_ID"), transformId, 0);
         DataObject dataObject = DBHandler.getPersistenceLiteObject().get("ADSUIColumnTransformConfigurations", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSUIColumnTransformConfigurations");
            this.setClassName(row.get("CLASS").toString());
            this.setMethodName(row.get("METHOD").toString());
            if (row.get("DEFAULT_ARGS") != null) {
               this.setTransFormerDefaultArguments(row.get("DEFAULT_ARGS").toString().split(","));
            }
         }
      } catch (DataAccessException var5) {
         LOGGER.log(Level.SEVERE, "Exception in TransformerDataCollector constructor ", (Throwable)var5);
         throw BaseStatusCode.getBaseStatusCode(7430);
      }
   }

   public String getClassName() {
      return this.className;
   }

   protected void setClassName(String className) {
      this.className = className;
   }

   public String getMethodName() {
      return this.methodName;
   }

   protected void setMethodName(String methodName) {
      this.methodName = methodName;
   }

   public Object[] getTransFormerDefaultArguments() {
      return this.transFormerDefaultArguments;
   }

   protected void setTransFormerDefaultArguments(String[] transFormerDefaultArguments) {
      this.transFormerDefaultArguments = transFormerDefaultArguments;
   }

   public Object[] getArguments() {
      return this.transFormerDefaultArguments != null && this.transFormerDefaultArguments.length > 0 ? this.transFormerDefaultArguments : null;
   }
}
