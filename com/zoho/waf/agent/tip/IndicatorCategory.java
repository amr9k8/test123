package com.zoho.waf.agent.tip;

public enum IndicatorCategory {
   BOT("bot", 1),
   TOR("tor", 2),
   PROXY("proxy", 3),
   MALICIOUS("malicious", 4),
   C2C("c2", 5),
   PHISHING("phishing", 6),
   EXFILTRATION("exfiltration", 7),
   SPAM("spam", 8);

   private int type;
   private String indicatorType;

   private IndicatorCategory(String indicatorType, int type) {
      this.indicatorType = indicatorType;
      this.type = type;
   }

   public int getType() {
      return this.type;
   }

   public String getIndicatorType() {
      return this.indicatorType;
   }

   public static String getIndicatorType(int val) {
      IndicatorCategory indType = getIndicatorCategory(val);
      return indType != null ? indType.getIndicatorType() : null;
   }

   public static IndicatorCategory getIndicatorCategory(int val) {
      for (IndicatorCategory indType : values()) {
         if (indType.getType() == val) {
            return indType;
         }
      }

      return null;
   }

   public static int getType(String indicatorType) {
      for (IndicatorCategory indType : values()) {
         if (indicatorType.startsWith(indType.getIndicatorType())) {
            return indType.getType();
         }
      }

      return -1;
   }

   // $VF: synthetic method
   private static IndicatorCategory[] $values() {
      return new IndicatorCategory[]{BOT, TOR, PROXY, MALICIOUS, C2C, PHISHING, EXFILTRATION, SPAM};
   }
}
