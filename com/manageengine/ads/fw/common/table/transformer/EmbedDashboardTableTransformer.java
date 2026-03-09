package com.manageengine.ads.fw.common.table.transformer;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.EmbedDashboardUtils;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import org.json.JSONObject;

public class EmbedDashboardTableTransformer {
   public Long getTimeRangeValue(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      return (Long)row.get(defaultArgs[0]);
   }

   public String getAdditionalParams(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws BaseStatusCode {
      JSONObject data = new JSONObject();
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      Long uniqueId = (Long)row.get(defaultArgs[0]);
      data.put("ID", uniqueId);
      EmbedDashboardUtils.getEmbedDashboardAdapter().fillResponse(data);
      return data.getString("ADDITIONAL_PARAMS");
   }

   public String getCreatedTime(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      Long createdTime = (Long)row.get(defaultArgs[0]);
      return LocalDateTime.ofInstant(Instant.ofEpochSecond(createdTime), ZoneId.systemDefault())
         .format(DateTimeFormatter.ofPattern(this.getDateTimeFormat(), rb.getLocale()));
   }

   public String getExpiryTime(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      String never = rb.getString("ads.home.layout.embed_dashboard.status.never");
      String expired = rb.getString("ads.home.layout.embed_dashboard.status.expired");
      Long expiryTime = (Long)row.get(defaultArgs[0]);
      Long currenttime = System.currentTimeMillis() / 1000L;
      String ExpiryDateTime;
      if (expiryTime == 0L) {
         ExpiryDateTime = never;
      } else if (expiryTime < currenttime) {
         ExpiryDateTime = "<span class='text-danger' data-original-title='status'>" + expired + "</span>";
      } else {
         ExpiryDateTime = LocalDateTime.ofInstant(Instant.ofEpochSecond(expiryTime), ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern(this.getDateTimeFormat(), rb.getLocale()));
      }

      return ExpiryDateTime;
   }

   public String resolveI18NValue(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      Locale locale = (Locale)additionalArgs.get("conversionLocale");
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);
      return resourceBundle.getString(obj.toString());
   }

   public String getKey(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      Integer value = Integer.parseInt(String.valueOf((Long)row.get(defaultArgs[0])));
      return EmbedDashboardUtils.getTimeRangeValue(null, value);
   }

   public String getDateTimeFormat() {
      long userId = UserHandler.getUserId();
      return PersonalizeUtil.getDateTimeFormat(userId).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss");
   }
}
