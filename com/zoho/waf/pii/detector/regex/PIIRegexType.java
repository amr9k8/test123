package com.zoho.waf.pii.detector.regex;

import com.zoho.waf.util.format.DataFormat;
import java.util.regex.Pattern;

public class PIIRegexType {
   private Pattern pattern;
   private Float score;
   private Integer min_len;
   private Integer max_len;

   public PIIRegexType(DataFormat regexData) {
      this.pattern = Pattern.compile(regexData.getString("regex"));
      this.score = Float.parseFloat(regexData.getString("score"));
      this.min_len = Integer.parseInt(regexData.getString("min-len"));
      this.max_len = Integer.parseInt(regexData.getString("max-len"));
   }

   public Pattern getPattern() {
      return this.pattern;
   }

   public Float getScore() {
      return this.score;
   }

   public Integer getMinimumLength() {
      return this.min_len;
   }

   public Integer getMaximumLength() {
      return this.max_len;
   }

   @Override
   public String toString() {
      return " Regex: " + this.pattern.pattern() + " Score: " + this.score + " Minimum Length: " + this.min_len + " Maximum Length: " + this.max_len;
   }
}
