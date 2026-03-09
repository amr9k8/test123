package javax.activation;

import java.util.Enumeration;
import java.util.Hashtable;

public class MimeTypeParameterList {
   private Hashtable parameters = new Hashtable();
   private static final String TSPECIALS = "()<>@,;:/[]?=\\\"";

   public MimeTypeParameterList() {
   }

   public MimeTypeParameterList(String var1) throws MimeTypeParseException {
      this.parse(var1);
   }

   public String get(String var1) {
      return (String)this.parameters.get(var1.trim().toLowerCase());
   }

   public Enumeration getNames() {
      return this.parameters.keys();
   }

   public boolean isEmpty() {
      return this.parameters.isEmpty();
   }

   private static boolean isTokenChar(char var0) {
      return var0 > ' ' && var0 < 127 && "()<>@,;:/[]?=\\\"".indexOf(var0) < 0;
   }

   protected void parse(String var1) throws MimeTypeParseException {
      if (var1 != null) {
         int var2 = var1.length();
         if (var2 > 0) {
            int var3 = skipWhiteSpace(var1, 0);

            while (var3 < var2 && var1.charAt(var3) == ';') {
               var3 = skipWhiteSpace(var1, ++var3);
               if (var3 >= var2) {
                  return;
               }

               int var5 = var3;

               while (var3 < var2 && isTokenChar(var1.charAt(var3))) {
                  var3++;
               }

               String var6 = var1.substring(var5, var3).toLowerCase();
               var3 = skipWhiteSpace(var1, var3);
               if (var3 >= var2 || var1.charAt(var3) != '=') {
                  throw new MimeTypeParseException("Couldn't find the '=' that separates a parameter name from its value.");
               }

               var3 = skipWhiteSpace(var1, ++var3);
               if (var3 >= var2) {
                  throw new MimeTypeParseException("Couldn't find a value for parameter named " + var6);
               }

               char var4 = var1.charAt(var3);
               String var7;
               if (var4 == '"') {
                  if (++var3 >= var2) {
                     throw new MimeTypeParseException("Encountered unterminated quoted parameter value.");
                  }

                  for (var5 = var3; var3 < var2; var3++) {
                     var4 = var1.charAt(var3);
                     if (var4 == '"') {
                        break;
                     }

                     if (var4 == '\\') {
                        var3++;
                     }
                  }

                  if (var4 != '"') {
                     throw new MimeTypeParseException("Encountered unterminated quoted parameter value.");
                  }

                  var7 = unquote(var1.substring(var5, var3));
                  var3++;
               } else {
                  if (!isTokenChar(var4)) {
                     throw new MimeTypeParseException("Unexpected character encountered at index " + var3);
                  }

                  var5 = var3;

                  while (var3 < var2 && isTokenChar(var1.charAt(var3))) {
                     var3++;
                  }

                  var7 = var1.substring(var5, var3);
               }

               this.parameters.put(var6, var7);
               var3 = skipWhiteSpace(var1, var3);
            }

            if (var3 < var2) {
               throw new MimeTypeParseException("More characters encountered in input than expected.");
            } else {
               return;
            }
         }
      }
   }

   private static String quote(String var0) {
      boolean var1 = false;
      int var2 = var0.length();

      for (int var3 = 0; var3 < var2 && !var1; var3++) {
         var1 = isTokenChar(var0.charAt(var3)) ^ true;
      }

      if (!var1) {
         return var0;
      } else {
         StringBuffer var4 = new StringBuffer();
         var4.ensureCapacity((int)(var2 * 1.5));
         var4.append('"');

         for (int var5 = 0; var5 < var2; var5++) {
            char var6 = var0.charAt(var5);
            if (var6 == '\\' || var6 == '"') {
               var4.append('\\');
            }

            var4.append(var6);
         }

         var4.append('"');
         return var4.toString();
      }
   }

   public void remove(String var1) {
      this.parameters.remove(var1.trim().toLowerCase());
   }

   public void set(String var1, String var2) {
      this.parameters.put(var1.trim().toLowerCase(), var2);
   }

   public int size() {
      return this.parameters.size();
   }

   private static int skipWhiteSpace(String var0, int var1) {
      int var2 = var0.length();

      while (var1 < var2 && Character.isWhitespace(var0.charAt(var1))) {
         var1++;
      }

      return var1;
   }

   public String toString() {
      StringBuffer var1 = new StringBuffer();
      var1.ensureCapacity(this.parameters.size() * 16);
      Enumeration var2 = this.parameters.keys();

      while (var2.hasMoreElements()) {
         String var3 = (String)var2.nextElement();
         var1.append("; ");
         var1.append(var3);
         var1.append('=');
         var1.append(quote((String)this.parameters.get(var3)));
      }

      return var1.toString();
   }

   private static String unquote(String var0) {
      int var1 = var0.length();
      StringBuffer var2 = new StringBuffer();
      var2.ensureCapacity(var1);
      boolean var3 = false;

      for (int var4 = 0; var4 < var1; var4++) {
         char var5 = var0.charAt(var4);
         if (!var3 && var5 != '\\') {
            var2.append(var5);
         } else if (var3) {
            var2.append(var5);
            var3 = false;
         } else {
            var3 = true;
         }
      }

      return var2.toString();
   }
}
