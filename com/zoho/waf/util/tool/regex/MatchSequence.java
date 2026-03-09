package com.zoho.waf.util.tool.regex;

import com.zoho.waf.util.WAFCommonUtil;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class MatchSequence {
   private static final String PATTERN = "pattern";
   private static final String SAMPLE = "sample";
   private String name;
   private List<String> samples;
   private int id;
   private Pattern pattern;

   public MatchSequence(Object name, Map<?, ?> characters) {
      this.name = name.toString();
      this.id = WAFCommonUtil.toInt(characters.get("id"));
      Object patternObj = characters.get("pattern");
      if (patternObj != null) {
         this.pattern = Pattern.compile(String.valueOf(patternObj));
      }

      Object matchSeqObject = characters.get("sample");
      if (matchSeqObject != null) {
         if (matchSeqObject instanceof String) {
            this.samples = Arrays.asList(matchSeqObject.toString());
         } else {
            this.samples = (List<String>)matchSeqObject;
         }
      }
   }

   public List<String> getSample() {
      return this.samples;
   }

   public String getCharacterName() {
      return this.name;
   }

   public int getId() {
      return this.id;
   }

   public Pattern getPattern() {
      return this.pattern;
   }
}
