package org.tanukisoftware.wrapper;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;

final class WrapperInfo {
   private static final String m_version = "3.5.51";
   private static final Calendar m_build = Calendar.getInstance();

   static String getVersion() {
      return "3.5.51";
   }

   static String getBuildTime() {
      DateFormat df = new SimpleDateFormat("HH:mm zz MMM d, yyyy");
      return df.format(m_build.getTime());
   }

   private WrapperInfo() {
   }

   static {
      Calendar buildDate = Calendar.getInstance();
      Calendar buildTime = Calendar.getInstance();

      try {
         buildDate.setTime(new SimpleDateFormat("yyyyMMdd").parse("20221110"));
         buildTime.setTime(new SimpleDateFormat("HHmm").parse("1044"));
         m_build.set(buildDate.get(1), buildDate.get(2), buildDate.get(5), buildTime.get(11), buildTime.get(12));
      } catch (ParseException var3) {
         System.out.println("WrapperInfo: Can not parse build date: " + var3.getMessage());
      }
   }
}
