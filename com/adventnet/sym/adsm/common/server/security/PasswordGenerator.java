package com.adventnet.sym.adsm.common.server.security;

import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class PasswordGenerator {
   private static final int NO_OF_UPPER_CASE_CHARS = 1;
   private static Logger logger = Logger.getLogger(PasswordGenerator.class.getName());
   private static SecureRandom random = null;
   private static final int GEN_SPL_CHAR = 0;
   private static final int GEN_NUMERAL = 1;
   private static final int GEN_LOWER_ALPHABET = 2;
   private static final int GEN_UNICODE = 3;
   private static final int GEN_UPPER_ALPHABET = 4;
   private static final int MAX_PASSWORD_GEN_ATTEMPT = 30;

   public static StringBuffer createPassword(int passLen, Row pwdProps, String userName, String domainName, Long policyId) {
      StringBuffer password = new StringBuffer(passLen);
      Long loginId = ADMPUserHandler.getLoginId(userName, domainName);

      try {
         int passwordLengthUnaltered = passLen;
         int noOfNumerals = Integer.valueOf((String)pwdProps.get("NUMERAL_REQ"));
         int noOfSplChars = ((Long)pwdProps.get("NO_OF_SPL_CHARS")).intValue();
         int noOfUnicChars = Integer.valueOf((String)pwdProps.get("UNICODE_CHARS"));
         int noOfLowerCase = Integer.valueOf((String)pwdProps.get("LOWER_CASE"));
         int noOfUpperCase = Integer.valueOf((String)pwdProps.get("UPPER_CASE"));
         int alphaLength = passLen - noOfNumerals - noOfSplChars - noOfUnicChars - noOfUpperCase;
         int startsWithAlpha = Integer.valueOf((String)pwdProps.get("START_WITH_ALPHA"));
         logger.log(
            Level.FINE,
            "noOfNumerals :: "
               + noOfNumerals
               + " ::: noOfSplChars ::"
               + noOfSplChars
               + " ::: alphaLength ::"
               + alphaLength
               + " :::  startsWithAlpha :: "
               + startsWithAlpha
         );
         int splCharsAdded = 0;
         int numeralsAdded = 0;
         int unicCharsAdded = 0;
         int lowerCaseAdded = 0;
         int upperCaseAdded = 0;
         int lettersAdded = 0;
         boolean startLetter = false;
         int caseId = 0;
         int pwdGenLoopCount = 0;
         int pwdGenAttempt = 1;
         int pwdCheckAttempt = 1;
         JSONObject allowedChars = new JSONObject((String)DBUtil.getColumnValue("SystemUtility", "AUTO_GEN_PWD_ALLOWED_CHARS", null, new SSPPersistenceBean[0]));
         char[] ALPHA_LOWER = allowedChars.getString("ALPHA_LOWER").toCharArray();
         char[] ALPHA_UPPER = allowedChars.getString("ALPHA_UPPER").toCharArray();
         char[] NUMERIC = allowedChars.getString("NUMERIC").toCharArray();
         char[] SPL_CHARS = allowedChars.getString("SPL_CHARS").toCharArray();

         do {
            passLen = passwordLengthUnaltered;
            pwdGenLoopCount = 0;
            password = new StringBuffer(passwordLengthUnaltered);
            splCharsAdded = 0;
            numeralsAdded = 0;
            unicCharsAdded = 0;
            lettersAdded = 0;
            lowerCaseAdded = 0;
            upperCaseAdded = 0;
            startLetter = false;
            pwdCheckAttempt++;

            label198:
            while (passLen > 0 && pwdGenAttempt < 10) {
               if (pwdGenLoopCount > passwordLengthUnaltered * 30) {
                  passLen = passwordLengthUnaltered;
                  pwdGenLoopCount = 0;
                  password = new StringBuffer(passwordLengthUnaltered);
                  splCharsAdded = 0;
                  numeralsAdded = 0;
                  lowerCaseAdded = 0;
                  upperCaseAdded = 0;
                  unicCharsAdded = 0;
                  lettersAdded = 0;
                  startLetter = false;
                  pwdGenAttempt++;
                  logger.log(
                     Level.FINE,
                     "Generate pwd again with noOfNumerals :: "
                        + noOfNumerals
                        + " ::: noOfSplChars ::"
                        + noOfSplChars
                        + " ::: alphaLength ::"
                        + alphaLength
                        + " :::  startsWithAlpha :: "
                        + startsWithAlpha
                  );
               }

               pwdGenLoopCount++;
               if (startsWithAlpha == 0 || password.length() != 0) {
                  ArrayList arr = new ArrayList();
                  if (noOfSplChars - splCharsAdded > 0) {
                     arr.add(0);
                  }

                  if (noOfNumerals - numeralsAdded > 0) {
                     arr.add(1);
                  }

                  if (noOfUpperCase - upperCaseAdded > 0) {
                     arr.add(4);
                  }

                  if (alphaLength - lettersAdded > 0) {
                     arr.add(2);
                  }

                  if (noOfUnicChars - unicCharsAdded > 0) {
                     arr.add(3);
                  }

                  caseId = (Integer)arr.get(random.nextInt(arr.size()));
               } else if ((startsWithAlpha & 1) != 0) {
                  caseId = 4;
               } else if ((startsWithAlpha & 2) != 0) {
                  caseId = 2;
               } else if ((startsWithAlpha & 4) != 0) {
                  caseId = 0;
               } else if ((startsWithAlpha & 8) != 0) {
                  caseId = 1;
               }

               switch (caseId) {
                  case 0:
                     if (splCharsAdded >= noOfSplChars && ((startsWithAlpha & 4) == 0 || password.length() != 0)) {
                        break;
                     }

                     int splCharIdx = -1;
                     int loopCount = 0;
                     boolean isConditionNotSatisfied = false;
                     String excludedWords = (String)pwdProps.get("EXCLUDED_WORDS");

                     while (true) {
                        if (loopCount > 50) {
                           isConditionNotSatisfied = true;
                        } else {
                           loopCount++;
                           splCharIdx = random.nextInt(SPL_CHARS.length);
                           if (excludedWords != null && !excludedWords.equals("") && isExcludedWord(password.toString() + SPL_CHARS[splCharIdx], excludedWords)
                              )
                            {
                              continue;
                           }
                        }

                        if (!isConditionNotSatisfied) {
                           password.append(SPL_CHARS[splCharIdx]);
                           splCharsAdded++;
                           passLen--;
                        }
                        continue label198;
                     }
                  case 1:
                     if (numeralsAdded >= noOfNumerals && ((startsWithAlpha & 8) == 0 || password.length() != 0)) {
                        break;
                     }

                     int numIdx = -1;
                     int loopCount = 0;
                     boolean isConditionNotSatisfied = false;
                     String excludedWords = (String)pwdProps.get("EXCLUDED_WORDS");

                     while (true) {
                        if (loopCount > 30) {
                           isConditionNotSatisfied = true;
                        } else {
                           loopCount++;
                           numIdx = random.nextInt(NUMERIC.length);
                           if (excludedWords != null && !excludedWords.equals("") && isExcludedWord(password.toString() + NUMERIC[numIdx], excludedWords)) {
                              continue;
                           }
                        }

                        if (!isConditionNotSatisfied) {
                           password.append(NUMERIC[numIdx]);
                           numeralsAdded++;
                           passLen--;
                        }
                        continue label198;
                     }
                  case 2:
                     if (lowerCaseAdded >= noOfLowerCase && ((startsWithAlpha & 1) == 0 || password.length() != 0) && lettersAdded >= alphaLength) {
                        break;
                     }

                     int alphaIdx = -1;
                     int loopCount = 0;
                     boolean isConditionNotSatisfied = false;

                     do {
                        if (loopCount > 100) {
                           isConditionNotSatisfied = true;
                           break;
                        }

                        loopCount++;
                        alphaIdx = random.nextInt(ALPHA_LOWER.length);
                     } while (!isPolicySatisfied(password.toString() + ALPHA_LOWER[alphaIdx], pwdProps, alphaLength, userName));

                     if (!isConditionNotSatisfied) {
                        password.append(ALPHA_LOWER[alphaIdx]);
                        startLetter = true;
                        lettersAdded++;
                        lowerCaseAdded++;
                        passLen--;
                     }
                     break;
                  case 3:
                     if (unicCharsAdded >= noOfUnicChars) {
                        break;
                     }

                     String unic = "?";

                     while (unic.equals("?")) {
                        unic = Character.toString((char)random.nextLong());
                     }

                     password.append(unic);
                     unicCharsAdded++;
                     passLen--;
                     break;
                  case 4:
                     if (upperCaseAdded < noOfUpperCase || (startsWithAlpha & 1) != 0 && password.length() == 0) {
                        int alphaIdx = -1;
                        int loopCount = 0;
                        boolean isConditionNotSatisfied = false;

                        do {
                           if (loopCount > 100) {
                              isConditionNotSatisfied = true;
                              break;
                           }

                           loopCount++;
                           alphaIdx = random.nextInt(ALPHA_UPPER.length);
                        } while (!isPolicySatisfied(password.toString() + ALPHA_UPPER[alphaIdx], pwdProps, alphaLength, userName));

                        if (!isConditionNotSatisfied) {
                           password.append(ALPHA_UPPER[alphaIdx]);
                           startLetter = true;
                           upperCaseAdded++;
                           passLen--;
                        }
                     }
               }
            }
         } while ((PPEHandler.hibpCheck(password.toString()) || !PPEHandler.isPHSatisfied(policyId, loginId, password.toString())) && pwdCheckAttempt < 30);

         if ((Long)pwdProps.get("DISALLOW_DIGIT_AS_LAST_CHAR") != 0L) {
            password = removeDigitAtLast(password.toString());
         }
      } catch (Exception var35) {
         var35.printStackTrace();
      }

      return password;
   }

   private static boolean isPolicySatisfied(String password, Row pwdProps, int wordLength, String userName) {
      try {
         boolean preventRecurrence = isEnabled((String)pwdProps.get("PREVENT_REPEATED_CHARS"));
         if (wordLength > 0 && preventRecurrence && isRepeatedChar(password, Integer.valueOf((String)pwdProps.get("PREVENT_REPEATED_CHARS")))) {
            logger.log(Level.FINE, "Random Password fails in isRepeatedChar check");
            return false;
         }

         boolean preventUserName = isEnabled((String)pwdProps.get("PREVENT_CHARS_FRM_NAME"));
         if (wordLength > 0 && preventUserName && isFromUserName(userName, password, Long.valueOf((String)pwdProps.get("PREVENT_CHARS_FRM_NAME")))) {
            logger.log(Level.FINE, "Random Password fails in isFromUserName check");
            return false;
         }

         boolean isPalindromeSet = isEnabled((String)pwdProps.get("PALINDROME_REQ"));
         if (isPalindromeSet && isPalindrome(password)) {
            logger.log(Level.FINE, "Random Password fails in isPalindrome check");
            return false;
         }

         String excludedWords = (String)pwdProps.get("EXCLUDED_WORDS");
         if (excludedWords != null && !excludedWords.equals("") && isExcludedWord(password, excludedWords)) {
            logger.log(Level.FINE, "Random Password fails in isExcludedWord check");
            return false;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return true;
   }

   public static String generatePassword(Long policyId, String userName, String domainName) {
      Row pwdProp = APCUtil.getAppliedPwdPolicy(policyId);
      return generatePassword(pwdProp, userName, domainName, policyId);
   }

   public static String generatePassword(Row pwdProp, String userName, String domainName, Long policyId) {
      String genPassword = null;
      logger.log(Level.INFO, "generatePassword method Called");

      try {
         int passLen = 0;
         int minPassLen = ((Long)pwdProp.get("MIN_LEN")).intValue();
         int maxPassLen = ((Long)pwdProp.get("MAX_LEN")).intValue();
         if ((maxPassLen < 0 || maxPassLen <= minPassLen) && minPassLen != 0) {
            passLen = minPassLen;
         } else {
            if (maxPassLen <= 0) {
               maxPassLen = 7;
            }

            passLen = random.nextInt(maxPassLen + 1);

            while (passLen < minPassLen || passLen == 0) {
               passLen = random.nextInt(maxPassLen);
            }
         }

         int noOfNumerals = Integer.valueOf((String)pwdProp.get("NUMERAL_REQ"));
         int noOfSplChars = ((Long)pwdProp.get("NO_OF_SPL_CHARS")).intValue();
         int noOfLowerCase = Integer.valueOf((String)pwdProp.get("LOWER_CASE"));
         int noOfUpperCase = Integer.valueOf((String)pwdProp.get("UPPER_CASE"));
         int noOfUnicChars = Integer.valueOf((String)pwdProp.get("UNICODE_CHARS"));
         if (passLen < noOfNumerals + noOfSplChars + noOfUpperCase + noOfLowerCase + noOfUnicChars) {
            passLen = minPassLen != 0 ? minPassLen : noOfNumerals + noOfSplChars + noOfUpperCase + noOfLowerCase + noOfUnicChars;
         }

         int alphaLength = passLen - noOfNumerals - noOfSplChars;
         boolean startsWithAlpha = isEnabled((String)pwdProp.get("START_WITH_ALPHA"));
         StringBuffer password = createPassword(passLen, pwdProp, userName, domainName, policyId);
         genPassword = password.toString();
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      logger.log(Level.INFO, "generatePassword method Ends");
      return genPassword;
   }

   private static boolean isEnabled(String value) {
      return !"0".equals(value);
   }

   public static boolean isFromUserName(String userName, String pwd, Long isPreChFName) {
      try {
         boolean rep = false;
         String lowerPwd = pwd.toLowerCase();
         String uName = userName.toLowerCase();

         for (int i = 0; i < uName.length(); i++) {
            int condition = isPreChFName.intValue() != -1 ? i + isPreChFName.intValue() : i + uName.length();
            if (condition <= uName.length()) {
               String check = uName.substring(i, condition);
               if (lowerPwd.contains(check)) {
                  rep = true;
                  break;
               }
            }
         }

         return rep;
      } catch (Exception var9) {
         var9.printStackTrace();
         return false;
      }
   }

   public static boolean isRepeatedChar(String pwd, int repeatLength) {
      Boolean same = false;
      int[] a = new int[pwd.length()];
      int temp = 0;

      for (int i = 0; i < pwd.length(); i++) {
         a[i] = String.valueOf(pwd.charAt(i)).hashCode();
      }

      for (int i = 0; i < pwd.length(); i++) {
         temp = 0;

         for (int j = i + 1; j < pwd.length(); j++) {
            if (a[i] == a[j]) {
               temp++;
            }
         }

         if (temp == repeatLength) {
            same = true;
         }
      }

      return same;
   }

   public static boolean isLastCharDigit(String pwd, long lastDigit) {
      return lastDigit != 0L ? Character.isDigit(pwd.charAt(pwd.length() - 1)) : false;
   }

   public static StringBuffer removeDigitAtLast(String password) {
      StringBuffer pwdBuffer = new StringBuffer();

      for (int i = 1; i < password.length(); i++) {
         int a = password.charAt(i);
         if (a < 48 || a > 57) {
            char temp = password.charAt(i);
            password = password.substring(0, i) + password.charAt(password.length() - 1) + password.substring(i + 1);
            password = password.substring(0, password.length() - 1) + temp + password.substring(password.length() - 1 + 1);
            break;
         }
      }

      return pwdBuffer.append(password);
   }

   public static boolean isPalindrome(String pwd) {
      boolean palindrome = false;
      String lowerPwd = pwd.toLowerCase();
      String firstHalf = lowerPwd.substring(0, pwd.length() / 2);
      String secHalf = new StringBuffer(lowerPwd.substring(Math.round((float)(pwd.length() / 2)), pwd.length())).reverse().toString();
      if (firstHalf == secHalf) {
         palindrome = true;
      }

      return palindrome;
   }

   public static boolean isExcludedWord(String pwd, String exWords) {
      String[] arr = exWords.split(",");

      for (int i = 0; i < arr.length; i++) {
         if (pwd.indexOf(arr[i]) != -1) {
            return true;
         }
      }

      return false;
   }

   static {
      try {
         random = SecureRandom.getInstance("SHA256PRNG");
      } catch (NoSuchAlgorithmException var1) {
         random = new SecureRandom();
      }
   }
}
