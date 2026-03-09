package com.adventnet.sym.adsm.common.server.security;

import java.util.logging.Logger;

public class Encoder {
   private static Logger logger = Logger.getLogger(Encoder.class.getName());

   public static String convertToNewBase(String string) {
      if (string == null) {
         return null;
      } else {
         string = new StringBuffer().append(string).reverse().toString();
         int[] bits = new int[string.length()];
         StringBuffer whole = new StringBuffer();

         for (int k = 0; k < string.length(); k++) {
            bits[k] = string.charAt(k) - 28;
            StringBuffer temp3 = new StringBuffer().append(bits[k]);

            while (temp3.length() != 2) {
               temp3.insert(0, "0");
            }

            whole.append(temp3.toString());
         }

         string = whole.toString();
         return baseConvertor(string);
      }
   }

   private static String baseConvertor(String name1) {
      StringBuffer encoded = new StringBuffer();
      String[] base = new String[]{
         "0",
         "1",
         "2",
         "3",
         "4",
         "5",
         "6",
         "7",
         "8",
         "9",
         "a",
         "b",
         "c",
         "d",
         "e",
         "f",
         "g",
         "h",
         "i",
         "j",
         "k",
         "l",
         "m",
         "n",
         "o",
         "p",
         "q",
         "r",
         "s",
         "t",
         "u",
         "v",
         "w",
         "x",
         "y",
         "z",
         "A",
         "B",
         "C",
         "D",
         "E",
         "F",
         "G",
         "H",
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null
      };
      base[43] = "I";
      base[44] = "J";
      base[45] = "K";
      base[46] = "L";
      base[47] = "M";
      base[48] = "N";
      base[49] = "O";
      base[50] = "P";
      base[51] = "Q";
      base[52] = "R";
      base[53] = "S";
      base[54] = "T";
      base[55] = "U";
      base[56] = "V";
      base[57] = "W";
      base[58] = "X";
      base[59] = "Y";
      long quotient = 0L;
      long reminder = 0L;
      boolean check = false;
      int k1 = 0;
      new String(name1);

      for (int j1 = 0; j1 < name1.length(); j1++) {
         String fame = name1.substring(j1);
         StringBuffer part = new StringBuffer();
         int p = 0;
         k1 = 0;

         for (reminder = 0L; part.length() != 5 && k1 < fame.length(); k1++) {
            String test = fame.substring(p, k1 + 1);
            if (test.equals("0")) {
               part.append("0");
               p++;
            } else {
               quotient = Long.parseLong(test) / 60L;
               reminder = Long.parseLong(test) % 60L;
               StringBuffer elabtemp = new StringBuffer();
               if (quotient != 0L) {
                  elabtemp.append(quotient).toString();
               }

               String elab = elabtemp.toString();
               StringBuffer temp1 = new StringBuffer();

               for (int q = 0; q < elab.length(); q++) {
                  if (elab.length() != q + 1 && !elab.substring(q, q + 1).equals("0") && Integer.parseInt(elab.substring(q, q + 2)) < 60) {
                     temp1.append(base[Integer.parseInt(elab.substring(q, q + 2))]);
                     q++;
                  } else {
                     temp1.append(Integer.parseInt(elab.substring(q, q + 1)));
                  }
               }

               if (temp1.length() == 5 - part.length() || k1 == fame.length() - 1) {
                  part.append(temp1.toString());
               }
            }
         }

         part.append(base[(int)reminder]);
         encoded.append(part.toString());
         j1 = j1 + k1 - 1;
      }

      String toBeReturned = encoded.toString();
      int triplepos = 0;

      while ((triplepos = toBeReturned.indexOf("000")) != -1) {
         toBeReturned = new StringBuffer(toBeReturned).replace(triplepos, triplepos + 3, "Z").toString();
      }

      return toBeReturned;
   }

   public static String convertFromBase(String encodedString) throws Exception {
      if (encodedString == null) {
         return null;
      } else {
         encodedString = baseDeconvertor(encodedString);
         StringBuffer temp2 = new StringBuffer().append(encodedString);
         String[] strbits = new String[temp2.length() / 2];
         int[] intbits = new int[temp2.length() / 2];
         StringBuffer fin = new StringBuffer();

         for (int k = 0; k < temp2.length() / 2; k++) {
            strbits[k] = temp2.toString().substring(2 * k, 2 * k + 2);
            intbits[k] = Integer.parseInt(strbits[k]) + 28;
            fin.append((char)intbits[k]);
         }

         fin = new StringBuffer().append(fin).reverse();
         return fin.toString();
      }
   }

   private static String baseDeconvertor(String input) throws Exception {
      String[] base = new String[]{
         "0",
         "1",
         "2",
         "3",
         "4",
         "5",
         "6",
         "7",
         "8",
         "9",
         "a",
         "b",
         "c",
         "d",
         "e",
         "f",
         "g",
         "h",
         "i",
         "j",
         "k",
         "l",
         "m",
         "n",
         "o",
         "p",
         "q",
         "r",
         "s",
         "t",
         "u",
         "v",
         "w",
         "x",
         "y",
         "z",
         "A",
         "B",
         "C",
         "D",
         "E",
         "F",
         "G",
         "H",
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null
      };
      base[43] = "I";
      base[44] = "J";
      base[45] = "K";
      base[46] = "L";
      base[47] = "M";
      base[48] = "N";
      base[49] = "O";
      base[50] = "P";
      base[51] = "Q";
      base[52] = "R";
      base[53] = "S";
      base[54] = "T";
      base[55] = "U";
      base[56] = "V";
      base[57] = "W";
      base[58] = "X";
      base[59] = "Y";
      int Zpos = 0;

      while ((Zpos = input.indexOf("Z")) != -1) {
         String temp1 = input.substring(0, Zpos);
         String temp2 = input.substring(Zpos + 1);
         input = temp1 + "000" + temp2;
      }

      StringBuffer answer = new StringBuffer();
      int k = 0;
      long reminder = 0L;

      for (int co = input.length() / 6; k < co; k++) {
         String part = input.substring(6 * k, 6 * k + 6);
         StringBuffer partnum = new StringBuffer();
         boolean startnum = false;

         for (int i = 0; i < 5; i++) {
            boolean isthere = false;

            for (int pos = 0; !isthere; pos++) {
               if (part.substring(i, i + 1).equals(base[pos])) {
                  isthere = true;
                  partnum.append(pos);
                  if (pos == 0) {
                     if (!startnum) {
                        answer.append("0");
                     }
                  } else {
                     startnum = true;
                  }
               }
            }
         }

         boolean isthere = false;

         for (int posx = 0; !isthere; posx++) {
            if (part.substring(5).equals(base[posx])) {
               isthere = true;
               reminder = posx;
            }
         }

         if (partnum.toString().equals("00000")) {
            if (reminder != 0L) {
               String tempo = new Long(reminder).toString();
               String temp1 = answer.toString().substring(0, answer.length() - tempo.length());
               answer = new StringBuffer(temp1).append(tempo);
            }
         } else {
            answer.append(Long.parseLong(partnum.toString()) * 60L + reminder);
         }
      }

      if (input.length() % 6 != 0) {
         String end = input.substring(6 * k);
         StringBuffer partnum = new StringBuffer();
         if (end.length() > 1) {
            int i = 0;
            boolean startnum = false;

            for (i = 0; i < end.length() - 1; i++) {
               boolean isthere = false;

               for (int posxx = 0; !isthere; posxx++) {
                  if (end.substring(i, i + 1).equals(base[posxx])) {
                     isthere = true;
                     partnum.append(posxx);
                     if (posxx == 0) {
                        if (!startnum) {
                           answer.append("0");
                        }
                     } else {
                        startnum = true;
                     }
                  }
               }
            }

            boolean isthere = false;

            for (int posxxx = 0; !isthere; posxxx++) {
               if (end.substring(i).equals(base[posxxx])) {
                  isthere = true;
                  reminder = posxxx;
               }
            }

            answer.append(Long.parseLong(partnum.toString()) * 60L + reminder);
         } else {
            boolean isthere = false;

            for (int posxxxx = 0; !isthere; posxxxx++) {
               if (end.equals(base[posxxxx])) {
                  isthere = true;
                  reminder = posxxxx;
               }
            }

            answer.append(reminder);
         }
      }

      return answer.toString();
   }

   public static void main(String[] args) throws Exception {
      System.out.println("To encode and decode");
      if (args.length == 0) {
         System.out.println("Please provide string to convert.");
      } else {
         String encode = convertToNewBase(args[0]);
         System.out.println("Encoded string : " + encode);
         String decode = convertFromBase(encode);
         System.out.println("Decoded string : " + decode);
      }
   }
}
