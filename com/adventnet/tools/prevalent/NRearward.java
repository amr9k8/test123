package com.adventnet.tools.prevalent;

public final class NRearward {
   private boolean rearward = false;
   private String[] props = null;
   private String userName = null;
   private String yek = null;
   private int product = -1;

   private NRearward() {
   }

   public NRearward(String user, String yek, int prod) {
      this.userName = user;
      this.yek = yek;
      this.product = prod;
   }

   public void onceMore() {
      this.compareTheValues(new String(this.decode()));
   }

   private void compareTheValues(String valueString) {
      this.props = new String[5];
      this.props[0] = valueString.substring(8, 15);
      this.props[1] = valueString.substring(0, 4);
      this.props[2] = valueString.substring(6, 8);
      if (valueString.substring(4, 5).equals("1")) {
         this.props[3] = "0";
      } else if (valueString.substring(4, 5).equals("0")) {
         this.props[3] = "1";
      } else {
         this.props[3] = valueString.substring(4, 5);
      }

      this.props[4] = valueString.substring(5, 6);
      if (this.props[0].equals(this.userName)) {
         this.rearward = true;
      } else {
         this.props = null;
      }
   }

   private void compareThis(String valueString) {
      this.props = new String[5];
      this.props[0] = valueString.substring(1, 9);
      this.props[1] = valueString.substring(9, 12);
      this.props[2] = "none";
      this.props[3] = valueString.substring(12, 13);
      this.props[4] = valueString.substring(13, 14);
      if (this.props[0].equals(this.processUserName(this.userName))) {
         this.rearward = true;
      } else {
         this.props = null;
      }
   }

   private void compareLatest(String valueString) {
      this.props = new String[5];
      this.props[0] = valueString.substring(1, 8);
      this.props[1] = valueString.substring(8, 10);
      this.props[2] = valueString.substring(12, 14);
      this.props[3] = valueString.substring(10, 11);
      this.props[4] = valueString.substring(11, 12);
      int prod = 0;

      try {
         prod = Integer.parseInt(this.props[2]);
      } catch (NumberFormatException var4) {
         prod = -2;
      }

      if (this.props[0].equals(this.processLatestUserName(this.userName)) && prod == this.product) {
         this.rearward = true;
      } else {
         this.props = null;
      }
   }

   public String[] getPropValues() {
      return this.props;
   }

   private char[] decode() {
      DString k = new DString();
      String keyString = DString.decode(this.yek);
      char[] decodedString = new char[15];

      try {
         for (int i = 0; i < 15; i += 2) {
            decodedString[i] = (char)(~(~keyString.charAt(i)) - 5);
         }

         int t_count = 13;

         for (int j = 1; t_count > 0; j += 2) {
            decodedString[t_count] = (char)(~(~keyString.charAt(j)) - 5);
            t_count -= 2;
         }
      } catch (Exception var6) {
      }

      return decodedString;
   }

   private boolean validateLatestKey() {
      String lyek = this.yek;
      this.compareLatest(new String(this.decode()));
      if (this.isValidationOk()) {
         Clientele.getInstance().getRegisterState(this.props[0], this.props[1], this.yek);
         return true;
      } else {
         return false;
      }
   }

   private boolean validateKey() {
      String lyek = this.yek;
      this.compareTheValues(new String(this.decode()));
      if (this.isValidationOk()) {
         Clientele.getInstance().getRegisterState(this.props[0], this.props[1], this.yek);
         return true;
      } else {
         return false;
      }
   }

   private boolean validateAnotherKey() {
      String lyek = this.yek;
      this.compareThis(new String(this.decode()));
      if (this.isValidationOk()) {
         Clientele.getInstance().getRegisterState(this.props[0], this.props[1], this.yek);
         return true;
      } else {
         return false;
      }
   }

   public boolean isValidationOk() {
      return this.rearward;
   }

   public void getRegistered() {
      if (this.userName == null || this.yek == null) {
         try {
            Indication in = Indication.getInstance();
            in.deSerialize();
            this.userName = in.getTheUserName();
            this.yek = in.getTheKey();
         } catch (Exception var2) {
            this.rearward = false;
         }
      }

      if (this.validateKey()) {
         this.rearward = true;
      } else if (this.validateAnotherKey()) {
         this.rearward = true;
      } else if (this.validateLatestKey()) {
         this.rearward = true;
      } else {
         this.props = new String[5];

         for (int i = 0; i < 5; i++) {
            this.props[i] = "0";
         }
      }
   }

   private String processUserName(String userName) {
      StringBuffer stringbuffer = new StringBuffer();
      String s = userName;
      int i = userName.length();
      if (i >= 16) {
         for (int j = 0; j < 16; j += 2) {
            stringbuffer.append(s.charAt(j));
         }
      } else if (i >= 8) {
         for (int k = 0; k < 8; k++) {
            stringbuffer.append(s.charAt(k));
         }
      } else {
         stringbuffer.append(userName);
         int l = 8 - i;

         for (int i1 = 1; i1 <= l; i1++) {
            stringbuffer.append("@");
         }
      }

      return stringbuffer.toString();
   }

   private String processLatestUserName(String userName) {
      StringBuffer stringbuffer = new StringBuffer();
      String s = userName;
      int l = userName.length();
      if (l >= 14) {
         for (int i = 0; i < 14; i += 2) {
            stringbuffer.append(s.charAt(i));
         }
      } else if (l >= 7) {
         for (int i = 0; i < 7; i++) {
            stringbuffer.append(s.charAt(i));
         }
      } else {
         stringbuffer.append(userName);
         int padlength = 7 - l;

         for (int i = 1; i <= padlength; i++) {
            stringbuffer.append("@");
         }
      }

      return stringbuffer.toString();
   }
}
