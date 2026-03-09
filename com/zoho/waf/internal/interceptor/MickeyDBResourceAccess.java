package com.zoho.waf.internal.interceptor;

import com.zoho.waf.agent.resource.DBResource;
import com.zoho.waf.api.resourceaccess.DBResourceAccess;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MickeyDBResourceAccess extends DBResourceAccess {
   private static final Logger LOGGER = Logger.getLogger(MickeyDBResourceAccess.class.getName());

   public MickeyDBResourceAccess(String tableName, int operationType) {
      super(new DBResource(tableName));
      this.setOperationType(operationType);
   }

   private void setOperationType(int operationType) {
      switch (operationType) {
         case 600:
            this.setCreate(true);
            break;
         case 601:
            this.setUpdate(true);
            break;
         case 602:
            this.setDelete(true);
            break;
         case 603:
            this.setRead(true);
         case 604:
            break;
         default:
            LOGGER.log(
               Level.SEVERE,
               "Invalid operation type: \"{0}\" has been passed for table name: \"{1}\"",
               new Object[]{operationType, this.getResource().getTableName()}
            );
      }
   }
}
