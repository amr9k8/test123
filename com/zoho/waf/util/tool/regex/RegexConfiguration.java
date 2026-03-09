package com.zoho.waf.util.tool.regex;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.YamlUtil;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class RegexConfiguration {
   private static Map<Integer, MatchSequence> matchSequences = new LinkedHashMap<>();
   private static Map<Integer, CharacterGroup> characterGroupMap = new HashMap<>();
   private static Map<String, TypeMapping> typeMappingMap = new HashMap<>();
   private static final Logger LOGGER = Logger.getLogger(RegexConfiguration.class.getName());

   public static void init(Map<String, Object> config) {
      Map<?, ?> characterGroups = (Map<?, ?>)config.get("CharacterGroups");

      for (Entry<?, ?> charGroup : characterGroups.entrySet()) {
         Map<?, ?> charGroupObj = (Map<?, ?>)charGroup.getValue();
         CharacterGroup characterGroup = new CharacterGroup(charGroup.getKey(), charGroupObj);
         characterGroupMap.put(characterGroup.getId(), characterGroup);
      }

      Map<?, ?> dataTypes = (Map<?, ?>)config.get("DataTypes");

      for (Entry<?, ?> dataType : dataTypes.entrySet()) {
         Map<?, ?> dataTypeObj = (Map<?, ?>)dataType.getValue();
         TypeMapping mapping = new TypeMapping(dataType.getKey(), dataTypeObj);
         typeMappingMap.put(mapping.getTypeName(), mapping);
      }
   }

   public static CharacterGroup getCharacterGroup(int id) {
      return characterGroupMap.get(id);
   }

   public static Map<Integer, CharacterGroup> getCharacterGroupMap() {
      return characterGroupMap;
   }

   public static Map<Integer, MatchSequence> getMatchSequences() {
      return matchSequences;
   }

   public static void main(String[] args) {
      String[] values = new String[]{"application/json"};
      String pattern = "[a-zA-Z0-9\\s@;!~`#$%^&*()-]+";
      RegexGenerator generator = new RegexGenerator(Arrays.asList(values));
      LOGGER.log(Level.SEVERE, "regex :: {0} ", new Object[]{generator.getRegex()});
      Pattern p = Pattern.compile(generator.getRegex());
   }

   static {
      InputStream inputStream = WAFCommonUtil.getResourceAsStream(RegexConfiguration.class, "pattern.yaml");
      if (inputStream != null) {
         Map<String, Object> config = YamlUtil.parseYamlDoc(inputStream);
         init(config);
         LOGGER.log(Level.SEVERE, " Successfully loaded \"pattern.yaml\"");
      }

      LOGGER.log(Level.SEVERE, " Character Groups : {0}, typeMapping : {1} ", new Object[]{characterGroupMap.size(), typeMappingMap.size()});
      InputStream matchSequenceInputStream = WAFCommonUtil.getResourceAsStream(RegexConfiguration.class, "match_sequence.yaml");
      if (matchSequenceInputStream != null) {
         Map<String, Object> config = YamlUtil.parseYamlDoc(matchSequenceInputStream);

         for (Entry<?, ?> matchSequenceObject : config.entrySet()) {
            MatchSequence matchSequence = new MatchSequence(matchSequenceObject.getKey(), (Map<?, ?>)matchSequenceObject.getValue());
            matchSequences.put(matchSequence.getId(), matchSequence);
         }

         LOGGER.log(Level.SEVERE, " Successfully loaded \"match_sequence.yaml\"");
      }

      LOGGER.log(Level.SEVERE, " No . of Match Sequences loaded : {0}", matchSequences.size());
   }
}
