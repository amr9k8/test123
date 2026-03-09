package com.zoho.waf.util.tool.regex;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class RegexGenerator {
   private static final String ONE_OR_MORE = "+";
   private static final String ZERO_OR_MORE = "*";
   private static final String ESCAPE = "\\";
   private static final String L_REGEX = "[";
   private static final String R_REGEX = "]";
   private List<String> input;
   private Pattern inputPattern;
   private List<Integer> inputPatternGroups = null;
   private List<String> inputPatterns = null;
   private List<Integer> matchedGroups = null;
   private boolean oneOrMore = true;
   private boolean zeroOrMore;

   public RegexGenerator(List<String> input) {
      this.input = input;
   }

   public RegexGenerator(String[] patterns) {
      this.inputPatterns = new ArrayList<>();
      boolean flag = false;

      for (int i = 0; i < patterns.length; i++) {
         String stringPattern = patterns[i];
         if (stringPattern.endsWith("*") && !flag) {
            flag = true;
         }

         if ((!stringPattern.startsWith("[") || !stringPattern.endsWith("+")) && !stringPattern.endsWith("*")) {
            if (stringPattern.startsWith("[")) {
               stringPattern = stringPattern.substring(1, stringPattern.length() - 1);
            } else if (stringPattern.endsWith("+") || stringPattern.endsWith("*")) {
               stringPattern = stringPattern.substring(0, stringPattern.length() - 1);
            }
         } else {
            stringPattern = stringPattern.substring(1, stringPattern.length() - 2);
         }

         this.inputPatterns.add(stringPattern);
      }

      this.zeroOrMore = flag;
   }

   public RegexGenerator(List<String> input, String[] patterns) {
      this(patterns);
      this.input = input;
   }

   public RegexGenerator(List<String> input, Pattern regex) {
      this.input = input;
      this.inputPattern = regex;
      if (regex != null) {
         String pattern = regex.pattern();
         if (pattern.startsWith("[") && (pattern.endsWith("+") || pattern.endsWith("*"))) {
            this.inputPatternGroups = new ArrayList<>();
            int length = pattern.length();
            pattern = pattern.substring(1, length - 2);

            for (CharacterGroup group : RegexConfiguration.getCharacterGroupMap().values()) {
               String value = group.getValue();
               if (pattern.contains(value)) {
                  pattern = pattern.replace(value, "");
                  this.inputPatternGroups.add(group.getId());
               }
            }
         }
      }
   }

   public String getRegexForPatterns() {
      if (this.inputPatterns == null) {
         return null;
      } else {
         if (this.matchedGroups == null) {
            this.matchedGroups = new ArrayList<>();
         }

         Iterator<Entry<Integer, CharacterGroup>> itr = RegexConfiguration.getCharacterGroupMap().entrySet().iterator();

         while (itr.hasNext() && this.inputPatterns.size() != 0) {
            CharacterGroup group = itr.next().getValue();
            String value = group.getValue();

            for (int i = 0; i < this.inputPatterns.size(); i++) {
               String pattern = this.inputPatterns.get(i);
               if (pattern.contains(value)) {
                  this.inputPatterns.set(i, pattern.replace(value, ""));
                  if (!this.matchedGroups.contains(group.getId())) {
                     this.matchedGroups.add(group.getId());
                  }

                  this.inputPatterns.remove("");
               }
            }
         }

         this.normalizeAndSortMatchedGroups();
         return this.getRegex();
      }
   }

   public String getRegex() {
      if (this.matchedGroups == null) {
         this.generateRegex();
      }

      StringBuilder builder = new StringBuilder();
      builder.append("[");

      for (Integer groupId : this.matchedGroups) {
         CharacterGroup group = RegexConfiguration.getCharacterGroup(groupId);
         if (group.isRegexEntity()) {
            builder.append("\\");
         }

         builder.append(group.getValue());
      }

      builder.append("]");
      if (this.zeroOrMore) {
         builder.append("*");
      } else if (this.oneOrMore) {
         builder.append("+");
      }

      return builder.toString();
   }

   private void generateRegex() {
      StringBuilder builder = new StringBuilder();

      for (String inputValue : this.input) {
         if ("".equals(inputValue.trim())) {
            this.oneOrMore = false;
         }

         if (this.inputPattern == null || !this.inputPattern.matcher(inputValue).matches()) {
            builder.append(inputValue);
         }
      }

      String fullString = builder.toString();
      this.matchedGroups = new ArrayList<>();
      Iterator<Entry<Integer, CharacterGroup>> itr = RegexConfiguration.getCharacterGroupMap().entrySet().iterator();

      while (itr.hasNext() && fullString.length() != 0) {
         CharacterGroup group = itr.next().getValue();
         if (this.inputPatternGroups == null || !this.inputPatternGroups.contains(group.getId())) {
            Pattern pattern = group.getPattern();
            if (pattern != null) {
               int before = fullString.length();
               fullString = pattern.matcher(fullString).replaceAll("");
               int after = fullString.length();
               if (before > after) {
                  this.matchedGroups.add(group.getId());
               }
            } else if (fullString.indexOf(group.getValue()) != -1) {
               this.matchedGroups.add(group.getId());
            }
         }
      }

      if (this.inputPatternGroups != null) {
         this.matchedGroups.addAll(this.inputPatternGroups);
      }

      this.normalizeAndSortMatchedGroups();
   }

   public void normalizeAndSortMatchedGroups() {
      for (Integer groupId : new ArrayList<>(this.matchedGroups)) {
         CharacterGroup group = RegexConfiguration.getCharacterGroup(groupId);

         for (CharacterGroup parent = group.getParent(); parent != null; parent = parent.getParent()) {
            if (this.matchedGroups.contains(parent.getId())) {
               this.matchedGroups.remove(groupId);
            }
         }
      }

      this.matchedGroups = this.matchedGroups.stream().sorted().collect(Collectors.toList());
   }

   public List<String> getInput() {
      return this.input;
   }

   public List<Integer> getMatchedGroups() {
      return this.matchedGroups;
   }

   public List<Integer> getInputPatternGroups() {
      return this.inputPatternGroups;
   }

   public static void main(String[] args) {
      String[] values = new String[]{"abc;", "bcd;"};
      new RegexGenerator(Arrays.asList(values));
   }
}
