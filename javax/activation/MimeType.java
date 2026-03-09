package javax.activation;

import java.io.Externalizable;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;

public class MimeType implements Externalizable {
   private String primaryType;
   private String subType;
   private MimeTypeParameterList parameters;
   private static final String TSPECIALS = "()<>@,;:/[]?=\\\"";

   public MimeType() {
      this.primaryType = "application";
      this.subType = "*";
      this.parameters = new MimeTypeParameterList();
   }

   public MimeType(String var1) throws MimeTypeParseException {
      this.parse(var1);
   }

   public MimeType(String var1, String var2) throws MimeTypeParseException {
      if (this.isValidToken(var1)) {
         this.primaryType = var1.toLowerCase();
         if (this.isValidToken(var2)) {
            this.subType = var2.toLowerCase();
            this.parameters = new MimeTypeParameterList();
         } else {
            throw new MimeTypeParseException("Sub type is invalid.");
         }
      } else {
         throw new MimeTypeParseException("Primary type is invalid.");
      }
   }

   public String getBaseType() {
      return this.primaryType + "/" + this.subType;
   }

   public String getParameter(String var1) {
      return this.parameters.get(var1);
   }

   public MimeTypeParameterList getParameters() {
      return this.parameters;
   }

   public String getPrimaryType() {
      return this.primaryType;
   }

   public String getSubType() {
      return this.subType;
   }

   private static boolean isTokenChar(char var0) {
      return var0 > ' ' && var0 < 127 && "()<>@,;:/[]?=\\\"".indexOf(var0) < 0;
   }

   private boolean isValidToken(String var1) {
      int var2 = var1.length();
      if (var2 <= 0) {
         return false;
      } else {
         for (int var3 = 0; var3 < var2; var3++) {
            char var4 = var1.charAt(var3);
            if (!isTokenChar(var4)) {
               return false;
            }
         }

         return true;
      }
   }

   public boolean match(String var1) throws MimeTypeParseException {
      return this.match(new MimeType(var1));
   }

   public boolean match(MimeType var1) {
      return this.primaryType.equals(var1.getPrimaryType())
         && (this.subType.equals("*") || var1.getSubType().equals("*") || this.subType.equals(var1.getSubType()));
   }

   private void parse(String var1) throws MimeTypeParseException {
      int var2 = var1.indexOf(47);
      int var3 = var1.indexOf(59);
      if (var2 < 0 && var3 < 0) {
         throw new MimeTypeParseException("Unable to find a sub type.");
      } else if (var2 < 0 && var3 >= 0) {
         throw new MimeTypeParseException("Unable to find a sub type.");
      } else {
         if (var2 >= 0 && var3 < 0) {
            this.primaryType = var1.substring(0, var2).trim().toLowerCase();
            this.subType = var1.substring(var2 + 1).trim().toLowerCase();
            this.parameters = new MimeTypeParameterList();
         } else {
            if (var2 >= var3) {
               throw new MimeTypeParseException("Unable to find a sub type.");
            }

            this.primaryType = var1.substring(0, var2).trim().toLowerCase();
            this.subType = var1.substring(var2 + 1, var3).trim().toLowerCase();
            this.parameters = new MimeTypeParameterList(var1.substring(var3));
         }

         if (!this.isValidToken(this.primaryType)) {
            throw new MimeTypeParseException("Primary type is invalid.");
         } else if (!this.isValidToken(this.subType)) {
            throw new MimeTypeParseException("Sub type is invalid.");
         }
      }
   }

   public void readExternal(ObjectInput var1) throws IOException, ClassNotFoundException {
      try {
         this.parse(var1.readUTF());
      } catch (MimeTypeParseException var3) {
         throw new IOException(var3.toString());
      }
   }

   public void removeParameter(String var1) {
      this.parameters.remove(var1);
   }

   public void setParameter(String var1, String var2) {
      this.parameters.set(var1, var2);
   }

   public void setPrimaryType(String var1) throws MimeTypeParseException {
      if (!this.isValidToken(this.primaryType)) {
         throw new MimeTypeParseException("Primary type is invalid.");
      } else {
         this.primaryType = var1.toLowerCase();
      }
   }

   public void setSubType(String var1) throws MimeTypeParseException {
      if (!this.isValidToken(this.subType)) {
         throw new MimeTypeParseException("Sub type is invalid.");
      } else {
         this.subType = var1.toLowerCase();
      }
   }

   public String toString() {
      return this.getBaseType() + this.parameters.toString();
   }

   public void writeExternal(ObjectOutput var1) throws IOException {
      var1.writeUTF(this.toString());
      var1.flush();
   }
}
