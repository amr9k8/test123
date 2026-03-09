package com.manageengine.ads.fw.common.table.adapter;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import java.util.Locale;
import java.util.TimeZone;

public abstract class ClientTableDataAdapter {
   protected Locale locale = null;
   protected TimeZone timeZone = null;
   protected TableUniqueIdentifier tableIdentifier = null;
   protected String dateFormat = null;
   protected Long startTime = null;
   protected Long endTime = null;

   public ClientTableDataAdapter(TableUniqueIdentifier tableIdentifier, Locale locale, TimeZone timeZone, String dateFormat) {
      this(tableIdentifier, locale, timeZone, dateFormat, null, null);
   }

   public ClientTableDataAdapter(TableUniqueIdentifier tableIdentifier, Locale locale, TimeZone timeZone, String dateFormat, Long startTime, Long endTime) {
      this.tableIdentifier = tableIdentifier;
      this.locale = locale;
      this.timeZone = timeZone;
      this.dateFormat = dateFormat;
      this.startTime = startTime;
      this.endTime = endTime;
   }

   public TableUniqueIdentifier getTableIdentifier() {
      return this.tableIdentifier;
   }

   public abstract long getTotalCount() throws BaseStatusCode;
}
