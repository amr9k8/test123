package com.adventnet.beans.xtable;

import java.awt.Cursor;

class XTable$1 implements Runnable {
   // $VF: synthetic field
   private final XTable this$0;

   XTable$1(XTable var1) {
      this.this$0 = var1;
   }

   public void run() {
      this.this$0.updateUI();
      this.this$0.setCursor(new Cursor(0));
      this.this$0.getXTableHeader().setCursor(new Cursor(0));
      this.this$0.getXTableHeader().repaint();
   }
}
