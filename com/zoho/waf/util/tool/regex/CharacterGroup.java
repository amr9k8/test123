package com.zoho.waf.util.tool.regex;

import java.util.Map;
import java.util.regex.Pattern;

public class CharacterGroup {
   private CharacterGroup parent = null;
   private int parentId = -1;
   private String name;
   private int id;
   private boolean isRegexEntity;
   private String value = null;
   private Pattern pattern = null;

   public CharacterGroup(Object name, Map<?, ?> map) {
      this.name = name.toString();
      this.id = (Integer)map.get("id");
      Object valueObj = map.get("value");
      if (valueObj != null) {
         this.value = valueObj.toString();
      }

      Object parentObj = map.get("parent");
      if (parentObj != null) {
         this.parentId = (Integer)parentObj;
      }

      Object patternObj = map.get("pattern");
      if (patternObj != null) {
         this.pattern = Pattern.compile(patternObj.toString());
      }

      Object entityObj = map.get("entity");
      if (entityObj != null) {
         this.isRegexEntity = (Boolean)entityObj;
      }
   }

   public String getName() {
      return this.name;
   }

   public int getId() {
      return this.id;
   }

   public String getValue() {
      return this.value;
   }

   public Pattern getPattern() {
      return this.pattern;
   }

   public boolean isRegexEntity() {
      return this.isRegexEntity;
   }

   public CharacterGroup getParent() {
      if (this.parent == null && this.parentId != -1) {
         this.parent = RegexConfiguration.getCharacterGroup(this.parentId);
      }

      return this.parent;
   }
}
