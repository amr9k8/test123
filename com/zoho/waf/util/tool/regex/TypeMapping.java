package com.zoho.waf.util.tool.regex;

import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TypeMapping {
   private String typeName;
   private TypeDefinition.TYPE type;
   private List<CharacterGroup> characterGroups = new ArrayList<>();

   public TypeMapping(Object name, Map<?, ?> map) {
      this.typeName = name.toString();
      this.type = TypeDefinition.TYPE.valueOf(StringUtil.toUpperCase(this.typeName));

      for (Integer id : (List)map.get("id")) {
         this.characterGroups.add(RegexConfiguration.getCharacterGroup(id));
      }
   }

   public String getTypeName() {
      return this.typeName;
   }

   public TypeDefinition.TYPE getType() {
      return this.type;
   }
}
