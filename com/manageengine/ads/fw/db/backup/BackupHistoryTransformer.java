package com.manageengine.ads.fw.db.backup;

import com.adventnet.ds.query.Column;
import com.adventnet.iam.security.SecurityUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.table.request.handler.data.RequestDataAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.util.Date;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class BackupHistoryTransformer {
   private static final Logger LOGGER = Logger.getLogger(BackupHistoryTransformer.class.getName());

   public String formatDateForUI(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      try {
         JSONObject dateFormat = new JSONObject();
         RequestDataAdapter requestDataAdapter = ObjectFactory.getInstance().getRequestDataAdapter();
         requestDataAdapter.getDateTimeFormat(UserHandler.getUserId(), SecurityUtil.getCurrentRequest(), dateFormat, TimeUtil.getConfiguredTimeZone());
         if (!dateFormat.has("DATE_FORMAT")) {
            dateFormat.put("DATE_FORMAT", PersonalizeUtil.getPersonalizeSettings(UserHandler.getUserId()));
         }

         Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
         Date date = new Date((Long)row.get(defaultArgs[0]));
         return TimeUtil.convertToTimeZone(dateFormat.optJSONObject("DATE_FORMAT").optString("TIME_ZONE"), date, dateFormat.optJSONObject("DATE_FORMAT"));
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in convertToUIDataFormat", (Throwable)var8);
         return null;
      }
   }

   public String convertStatusMessage(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         int status = (Integer)obj;
         switch (status) {
            case 1:
               return rb.getString("ads.admin.autobackup.status.success");
            case 2:
               return rb.getString("ads.admin.autobackup.status.failed");
            case 3:
               return rb.getString("ads.admin.autobackup.status.backup_running");
            case 4:
               return rb.getString("ads.admin.autobackup.status.halted");
            case 5:
               return rb.getString("ads.admin.autobackup.status.unsupported_db");
            default:
               return null;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in convertStatusMessage", (Throwable)var6);
         return null;
      }
   }
}
