package com.zoho.waf.util.tool.regex;

import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RegexPatternValidator {
   private static final Pattern BRACKET_QUANTIFIER_PATTERN = Pattern.compile("\\{\\d+,?\\d*\\}");
   private static final Integer SPACE_MATCH_SEQUENCE_ID = 3;
   private static final Integer SINGLE_SPACE_MATCH_SEQUENCE_ID = 35;
   private String regexPatternAsString;

   public RegexPatternValidator(String regexPattern) {
      this.regexPatternAsString = regexPattern;
   }

   public boolean isMatchesAllString() {
      Pattern regexPattern = Pattern.compile(this.removeQuantityQuantifier());

      for (MatchSequence matchSequenceGroup : RegexConfiguration.getMatchSequences().values()) {
         for (String matchSequence : matchSequenceGroup.getSample()) {
            if (!regexPattern.matcher(matchSequence).matches()
               && !SPACE_MATCH_SEQUENCE_ID.equals(matchSequenceGroup.getId())
               && !SINGLE_SPACE_MATCH_SEQUENCE_ID.equals(matchSequenceGroup.getId())) {
               return false;
            }
         }
      }

      return true;
   }

   private String removeQuantityQuantifier() {
      Matcher bracketQuantifierMatcher = BRACKET_QUANTIFIER_PATTERN.matcher(this.regexPatternAsString);
      if (bracketQuantifierMatcher.find()) {
         MatchResult matchResult = bracketQuantifierMatcher.toMatchResult();
         return this.regexPatternAsString.substring(0, matchResult.start()) + "+" + this.regexPatternAsString.substring(matchResult.end());
      } else {
         return this.regexPatternAsString;
      }
   }
}
