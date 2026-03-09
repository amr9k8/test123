package com.adventnet.tools.update;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Map.Entry;

public class DefaultReadMeHandler implements ReadMeHandler {
   private Map<ReadMe, List<String>> readMeVsCriteria = new LinkedHashMap<>();

   @Override
   public void setReadme(String readmeFile, String opensWith, String... criteria) {
      if (readmeFile != null && !readmeFile.trim().isEmpty()) {
         criteria = criteria != null && criteria.length > 0 ? criteria : new String[]{"default"};
         if (!this.readMeVsCriteria.containsValue(Arrays.asList(criteria))) {
            this.readMeVsCriteria.put(new ReadMe(readmeFile, opensWith), Arrays.asList(criteria));
         }
      } else {
         throw new NullPointerException("The readmeFile path cannot be null/empty");
      }
   }

   @Override
   public String[] getReadme(String... criteria) {
      if (criteria != null && criteria.length > 0) {
         String[] languages = null;
         if (criteria[0].startsWith("language:")) {
            languages = new String[]{"language:all", criteria[0]};

            for (String language : languages) {
               ReadMe readme = this.get(this.replace(language, 0, criteria));
               if (readme != null) {
                  return new String[]{readme.getReadmeFile(), readme.getOpensWith()};
               }
            }
         }
      }

      ReadMe defaultReadMe = this.getFromMap(Arrays.asList("default"));
      return new String[]{defaultReadMe.getReadmeFile(), defaultReadMe.getOpensWith()};
   }

   @Override
   public Map<ReadMe, Properties> getReadMeVsCriteria() {
      Map<ReadMe, Properties> criteriaAndReadMe = new LinkedHashMap<>();

      for (Entry<ReadMe, List<String>> criVsReadMeMap : this.readMeVsCriteria.entrySet()) {
         criteriaAndReadMe.put(criVsReadMeMap.getKey(), this.getProperties(criVsReadMeMap.getValue()));
      }

      return criteriaAndReadMe;
   }

   private Properties getProperties(List<String> valueList) {
      Properties props = new Properties();

      for (String values : valueList) {
         if (!values.equals("default")) {
            String[] valueArray = values.split(",");

            for (String criteria : valueArray) {
               String[] criArray = criteria.split(":");
               if (criArray.length > 1 && criArray[1] != null && !criArray[1].trim().isEmpty()) {
                  props.setProperty(criArray[0], criArray[1]);
               }
            }
         } else {
            props.setProperty("default", "");
         }
      }

      return props;
   }

   private ReadMe get(String[] criteriaAttributes) {
      return criteriaAttributes != null && this.readMeVsCriteria.containsValue(Arrays.asList(criteriaAttributes))
         ? this.getFromMap(Arrays.asList(criteriaAttributes))
         : null;
   }

   private ReadMe getFromMap(List<String> value) {
      for (Entry<ReadMe, List<String>> readmeMap : this.readMeVsCriteria.entrySet()) {
         if (Objects.equals(readmeMap.getValue(), value)) {
            return readmeMap.getKey();
         }
      }

      return new ReadMe();
   }

   private String[] replace(String replaceString, int position, String[] criteria) {
      criteria[position] = replaceString;
      return criteria;
   }
}
