package com.zoho.mickey.server.readonly.bean.interceptor;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.interceptor.NotificationPersistenceInterceptor;
import java.io.Serializable;

public class RONotificationInterceptor extends NotificationPersistenceInterceptor {
   public static final String RO_TOPIC = "ro_persisted_data";

   public RONotificationInterceptor() throws DataAccessException {
   }

   @Override
   protected void sendLMNotification(String cause, Serializable obj) throws DataAccessException {
      OperationInfo opInfo = (OperationInfo)obj;
      opInfo.setOperation(cause.toUpperCase());
      this.sendNotification(cause, opInfo, "ro_persisted_data");
   }
}
