package com.zoho.waf.pii.detector;

import com.zoho.waf.pii.PIIException;

public class PIIScoreFilter {
   public static final float DEFAULT_REGEX_SCORE = 0.8F;
   public static final float DEFAULT_DICTIONARY_SCORE = 0.8F;
   public static final float DEFAULT_REGEX_AND_DICTIONARY_SCORE = 0.8F;
   public static final float DEFAULT_OVERALL_SCORE = 0.8F;
   public float userScore;

   public PIIScoreFilter(float score) throws PIIException {
      if (!(score < 0.0F) && !(score > 1.0F)) {
         this.userScore = score;
      } else {
         throw new PIIException(PIIException.PIIErrorCode.INVALID_PII_DETECTOR_FILTER_CONFIGURATION);
      }
   }

   public boolean isValidScore(float detectedPIIscore) {
      return detectedPIIscore >= this.userScore;
   }
}
