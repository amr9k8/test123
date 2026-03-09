package com.zoho.waf.core.parser.useragent;

import java.util.regex.Pattern;

public enum DeviceType {
   MOBILE(
      "MOBILE",
      Pattern.compile(
         ".*(iphone|ipod|android|mobile|blackberry|opera mini|opera mobi|skyfire|maemo|windows phone|palm|iemobile|symbian|symbianos|fennec|mobile|sonyericsson|micromax|motorola|nokia|samsung|karbonn|htc|spice|lg-lg225|lg-a130|lg-cb630|alcatel|mtc540|acer_e101|amoi|ot-s686|ot-s692|asus-j206|asus-j501|asus-m303|asus-v80|asus-z801|cdm-8910|gt-i8350|gt-i8700|gt-i8710|gt-i8750|gt-i9300|gt-i9505|gt-s7530|le070|omnia 7|benq|(?:m|b|id)[ _]?bot[ _]?[0-9]+|power bot|generic smartphone|generic feature phone).*"
      )
   ),
   TABLET(
      "TABLET",
      Pattern.compile(
         ".*(ipad|iprod|android 3|sch-i800|tablet|playbook|tablet|kindle|gt-p1000|sgh-t849|sgh-i987|shw-m180s|shw-m180l|sph-p100|a511|dell streak|silk|a101it|a70bht|nook|mid7015|ideos s7|sc-01c|m[ _]bot[ _]tab).*"
      )
   ),
   TV("TV", Pattern.compile(".*(googletv|smarttv|nettv|hbbtv|TV|playstation|nitendo|kylo|libnup|lg|sansui).*")),
   DESKTOP("DESKTOP", Pattern.compile(".*(desktop|mac).*")),
   BOT("BOT", Pattern.compile(".*(bot|spider).*"));

   private final String key;
   private final Pattern value;

   private DeviceType(String key, Pattern value) {
      this.key = key;
      this.value = value;
   }

   public String getKey() {
      return this.key;
   }

   public Pattern getValue() {
      return this.value;
   }

   public static Pattern getPattern(DeviceType type) {
      return type.getValue();
   }

   // $VF: synthetic method
   private static DeviceType[] $values() {
      return new DeviceType[]{MOBILE, TABLET, TV, DESKTOP, BOT};
   }
}
