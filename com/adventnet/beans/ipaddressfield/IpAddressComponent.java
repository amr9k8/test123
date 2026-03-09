package com.adventnet.beans.ipaddressfield;

import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.StringTokenizer;
import java.util.Vector;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.Border;
import javax.swing.border.LineBorder;
import javax.swing.event.EventListenerList;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.PlainDocument;

public class IpAddressComponent extends JPanel implements FocusListener, ActionListener, KeyListener {
   private boolean tab = false;
   private int y = 0;
   public String validValues = "0123456789*.";
   private int length = 0;
   private boolean inst = false;
   private GridBagConstraints cons = new GridBagConstraints();
   private Insets inset;
   private int maxValue = 255;
   private EventListenerList eL = new EventListenerList();
   private EventListenerList kL = new EventListenerList();
   private Vector textVec = new Vector();
   private Vector labelVec = new Vector();
   private String separator;
   private boolean ipV6;
   // $VF: synthetic field
   static Class class$java$awt$event$ActionListener;
   // $VF: synthetic field
   static Class class$java$awt$event$KeyListener;

   public IpAddressComponent() {
      this.setSeparator(".");
      this.setLayout(new GridBagLayout());
      this.inset = new Insets(0, 0, 0, 0);
      this.setIpV6(false);
      this.setSize(225, 52);
      this.setVisible(true);
   }

   private void clearFields() {
      this.removeAll();
   }

   public boolean isIpV6() {
      return this.ipV6;
   }

   public void setIpV6(boolean var1) {
      this.ipV6 = var1;
      if (this.ipV6) {
         this.clearFields();
         this.setNumberOfFields(6);
      } else {
         this.clearFields();
         this.setNumberOfFields(4);
      }
   }

   private void setNumberOfFields(int var1) {
      int var2 = 0;
      if (this.textVec.size() > 0) {
         this.textVec.clear();
         this.labelVec.clear();
      }

      for (int var3 = 0; var3 < var1 - 1; var3++) {
         this.textVec.add(new JTextField(new IpAddressComponent.IpTextDocument(), "0", 3));
         ((JTextField)this.textVec.lastElement()).addFocusListener(this);
         ((JTextField)this.textVec.lastElement()).addActionListener(this);
         ((JTextField)this.textVec.lastElement()).addKeyListener(this);
         this.setConstraints(var2, 0, 1, 1, 1.0, 1.0, 10, 1, this.inset, 0, 0);
         var2++;
         this.add((JTextField)this.textVec.elementAt(var3), this.cons);
         this.setConstraints(var2, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
         var2++;
         this.labelVec.add(new JLabel("."));
         this.add((JLabel)this.labelVec.elementAt(var3), this.cons);
         ((JLabel)this.labelVec.elementAt(var3)).setText(this.getSeparator());
      }

      this.textVec.add(new JTextField(new IpAddressComponent.IpTextDocument(), "0", 3));
      this.setConstraints(var2, 0, 1, 1, 1.0, 1.0, 10, 1, this.inset, 0, 0);
      this.add((JTextField)this.textVec.elementAt(this.textVec.size() - 1), this.cons);
      ((JTextField)this.textVec.lastElement()).addFocusListener(this);
      ((JTextField)this.textVec.lastElement()).addActionListener(this);
      ((JTextField)this.textVec.lastElement()).addKeyListener(this);
      ((JTextField)this.textVec.firstElement()).selectAll();
      ((JTextField)this.textVec.firstElement()).requestFocus();
      this.setOpaque(true);
      this.setBackground(new Color(-1));
      this.setBorderToAllComponents(new LineBorder(new Color(-1), 0));
      this.setTextHorizontalAlignment(0);
      this.updateUI();
   }

   public void setConstraints(int var1, int var2, int var3, int var4, double var5, double var7, int var9, int var10, Insets var11, int var12, int var13) {
      this.cons.gridx = var1;
      this.cons.gridy = var2;
      this.cons.gridwidth = var3;
      this.cons.gridheight = var4;
      this.cons.weightx = var5;
      this.cons.weighty = var7;
      this.cons.anchor = var9;
      this.cons.fill = var10;
      this.cons.insets = var11;
      this.cons.ipadx = var12;
      this.cons.ipady = var13;
   }

   public void setOpaque(boolean var1) {
      super.setOpaque(var1);
      if (this.textVec != null && this.textVec.firstElement() != null) {
         for (int var2 = 0; var2 < this.textVec.size(); var2++) {
            ((JTextField)this.textVec.elementAt(var2)).setOpaque(var1);
         }
      }
   }

   public boolean isOpaque() {
      return super.isOpaque();
   }

   public void setForeground(Color var1) {
      super.setForeground(var1);
      if (this.textVec != null && this.textVec.firstElement() != null) {
         for (int var2 = 0; var2 < this.textVec.size(); var2++) {
            ((JTextField)this.textVec.elementAt(var2)).setForeground(var1);
         }
      }

      if (this.labelVec != null && this.labelVec.firstElement() != null) {
         for (int var3 = 0; var3 < this.labelVec.size(); var3++) {
            ((JLabel)this.labelVec.elementAt(var3)).setForeground(var1);
         }
      }
   }

   public Color getForeground() {
      return super.getForeground();
   }

   public void setBackground(Color var1) {
      super.setBackground(var1);
      if (this.textVec != null && this.textVec.firstElement() != null) {
         for (int var2 = 0; var2 < this.textVec.size(); var2++) {
            ((JTextField)this.textVec.elementAt(var2)).setBackground(var1);
         }
      }

      if (this.labelVec != null && this.labelVec.firstElement() != null) {
         for (int var3 = 0; var3 < this.labelVec.size(); var3++) {
            ((JLabel)this.labelVec.elementAt(var3)).setBackground(var1);
         }
      }
   }

   public Color getBackground() {
      return super.getBackground();
   }

   private void setBorderToAllComponents(Border var1) {
      this.setBorder(var1);
      if (this.textVec.firstElement() != null) {
         for (int var2 = 0; var2 < this.textVec.size(); var2++) {
            ((JTextField)this.textVec.elementAt(var2)).setBorder(var1);
         }
      }

      if (this.labelVec != null && this.labelVec.firstElement() != null) {
         for (int var3 = 0; var3 < this.labelVec.size(); var3++) {
            ((JLabel)this.labelVec.elementAt(var3)).setBorder(var1);
         }
      }
   }

   public void setTextHorizontalAlignment(int var1) {
      if (this.textVec.firstElement() != null) {
         for (int var2 = 0; var2 < this.textVec.size(); var2++) {
            ((JTextField)this.textVec.elementAt(var2)).setHorizontalAlignment(var1);
         }
      }
   }

   public int getTextHorizontalAlignment() {
      return ((JTextField)this.textVec.firstElement()).getHorizontalAlignment();
   }

   private void setSeparator(String var1) {
      this.separator = var1;

      for (int var2 = 0; var2 < this.labelVec.size(); var2++) {
         ((JLabel)this.labelVec.elementAt(var2)).setText(var1);
      }
   }

   private String getSeparator() {
      return this.separator;
   }

   private JTextField getIpAddressField(int var1) {
      return (JTextField)this.textVec.elementAt(var1);
   }

   public void setEditable(boolean var1) {
      for (int var2 = 0; var2 < this.textVec.size(); var2++) {
         ((JTextField)this.textVec.elementAt(var2)).setEditable(var1);
      }
   }

   public void setEnabled(boolean var1) {
      for (int var2 = 0; var2 < this.textVec.size(); var2++) {
         ((JTextField)this.textVec.elementAt(var2)).setEnabled(var1);
      }
   }

   public boolean isEnabled() {
      return ((JTextField)this.textVec.firstElement()).isEnabled();
   }

   public boolean isEditable() {
      return ((JTextField)this.textVec.firstElement()).isEditable();
   }

   public String getText() {
      if (!this.noEmptyString()) {
         return "";
      } else {
         String var1 = "";

         for (int var2 = 0; var2 < this.textVec.size() - 1; var2++) {
            var1 = var1 + ((JTextField)this.textVec.elementAt(var2)).getText() + this.getSeparator();
         }

         return var1 + ((JTextField)this.textVec.lastElement()).getText();
      }
   }

   public void setText(String var1) {
      if (var1 != null && !var1.equals("")) {
         StringTokenizer var2 = new StringTokenizer(var1, this.getSeparator());
         int[] var3 = new int[this.textVec.size()];
         if (var2.countTokens() == this.textVec.size()) {
            try {
               for (int var4 = 0; var4 < this.textVec.size(); var4++) {
                  var3[var4] = Integer.parseInt(this.checkSpecialCharacter((String)var2.nextElement()));
               }

               this.setValue(var3);
            } catch (NumberFormatException var5) {
               System.err.println("Unable to parse the specified string " + var1);
            }

            this.updateUI();
         } else {
            System.out.println(" The Number of Fields is not the same value as Number of given Values ");
            System.err.println("Specified string " + var1 + " is not valid.");
         }
      }
   }

   public int[] getValue() {
      int[] var1 = new int[this.textVec.size()];
      if (this.noEmptyString()) {
         for (int var2 = 0; var2 < this.textVec.size(); var2++) {
            var1[var2] = new Integer(this.checkSpecialCharacter(((JTextField)this.textVec.get(var2)).getText()));
         }
      }

      return var1;
   }

   private String checkSpecialCharacter(String var1) {
      if (var1.indexOf("*") > 0) {
         return "-1";
      } else {
         return "*".equals(var1) ? "-1" : var1;
      }
   }

   public void setValue(int[] var1) {
      if (var1 == null) {
         System.err.println("Specified value is not valid.");
      } else if (var1.length == this.textVec.size()) {
         for (int var2 = 0; var2 < this.textVec.size(); var2++) {
            this.setValueFor((JTextField)this.textVec.get(var2), var1[var2]);
         }
      }
   }

   private void setValueFor(JTextField var1, int var2) {
      if (var2 == -1) {
         var1.setText("*");
      } else {
         var1.setText("" + var2);
      }
   }

   private boolean noEmptyString() {
      for (int var1 = 0; var1 < this.textVec.size(); var1++) {
         if (((JTextField)this.textVec.get(var1)).getText().trim().equals("")) {
            return false;
         }
      }

      return true;
   }

   public void focusGained(FocusEvent var1) {
      ((JTextField)var1.getSource()).selectAll();
   }

   public void focusLost(FocusEvent var1) {
   }

   private int getMaxValue() {
      return this.maxValue;
   }

   private void setMaxValue(int var1) {
      this.maxValue = var1;
   }

   public void actionPerformed(ActionEvent var1) {
      Object var2 = var1.getSource();
      this.fireActionEvents(new ActionEvent(this, 0, null));
   }

   public void keyTyped(KeyEvent var1) {
      Object var2 = var1.getSource();
      this.fireTypedKeyEvent(new KeyEvent(this, 0, 0L, var1.getKeyCode(), var1.getKeyChar()));
   }

   public void keyPressed(KeyEvent var1) {
      Object var2 = var1.getSource();
      this.fireTypedKeyEvent(new KeyEvent(this, 0, 0L, var1.getKeyCode(), var1.getKeyChar()));
   }

   public void keyReleased(KeyEvent var1) {
      Object var2 = var1.getSource();
      this.fireTypedKeyEvent(new KeyEvent(this, 0, 0L, var1.getKeyCode(), var1.getKeyChar()));
   }

   private void fireActionEvents(ActionEvent var1) {
      Object[] var2 = this.eL.getListenerList();
      if (var2 != null) {
         for (byte var3 = 0; var3 < var2.length; var3 += 2) {
            ActionListener var4 = (ActionListener)var2[var3 + 1];
            var4.actionPerformed(var1);
         }
      }
   }

   public void fireTypedKeyEvent(KeyEvent var1) {
      Object[] var2 = this.kL.getListenerList();
      if (var2 != null) {
         for (byte var3 = 0; var3 < var2.length; var3 += 2) {
            KeyListener var4 = (KeyListener)var2[var3 + 1];
            var4.keyTyped(var1);
         }
      }
   }

   public void addActionListener(ActionListener var1) {
      this.eL
         .add(
            class$java$awt$event$ActionListener == null
               ? (class$java$awt$event$ActionListener = class$("java.awt.event.ActionListener"))
               : class$java$awt$event$ActionListener,
            var1
         );
   }

   public void removeActionListener(ActionListener var1) {
      this.eL
         .remove(
            class$java$awt$event$ActionListener == null
               ? (class$java$awt$event$ActionListener = class$("java.awt.event.ActionListener"))
               : class$java$awt$event$ActionListener,
            var1
         );
   }

   public void addKeyListener(KeyListener var1) {
      this.kL
         .add(
            class$java$awt$event$KeyListener == null
               ? (class$java$awt$event$KeyListener = class$("java.awt.event.KeyListener"))
               : class$java$awt$event$KeyListener,
            var1
         );
   }

   public void removeKeyListener(KeyListener var1) {
      this.kL
         .remove(
            class$java$awt$event$KeyListener == null
               ? (class$java$awt$event$KeyListener = class$("java.awt.event.KeyListener"))
               : class$java$awt$event$KeyListener,
            var1
         );
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   class IpTextDocument extends PlainDocument {
      public IpTextDocument() {
      }

      public void insertString(int var1, String var2, AttributeSet var3) throws BadLocationException {
         if (var2 != null) {
            for (int var4 = 0; var4 < var2.length(); var4++) {
               if (IpAddressComponent.this.validValues.indexOf(String.valueOf(var2.charAt(var4))) == -1) {
                  Toolkit.getDefaultToolkit().beep();
                  return;
               }
            }

            IpAddressComponent.this.length = this.getLength();
            if (IpAddressComponent.this.length > String.valueOf(IpAddressComponent.this.getMaxValue()).length() - 1) {
               Toolkit.getDefaultToolkit().beep();
            } else {
               String var5 = this.getText(0, this.getLength());
               StringBuffer var6 = null;
               if (IpAddressComponent.this.length == 0) {
                  var5 = var2;
               } else {
                  var6 = new StringBuffer(this.getText(0, this.getLength()));
                  var6.insert(var1, var2);
                  var5 = var6.toString();
               }

               for (int var7 = 0; var7 < var5.length(); var7++) {
                  if (var5.charAt(var7) == '*') {
                     super.remove(0, this.getLength());
                     super.insertString(0, "*", var3);
                     this.setNextFocus(this);
                     return;
                  }

                  if (var5.charAt(var7) == '.') {
                     this.setNextFocus(this);
                     return;
                  }
               }

               int var8 = Integer.parseInt(var5);
               if (var8 > IpAddressComponent.this.getMaxValue()) {
                  Toolkit.getDefaultToolkit().beep();
               } else {
                  if (IpAddressComponent.this.length == String.valueOf(IpAddressComponent.this.getMaxValue()).length() - 1) {
                     IpAddressComponent.this.tab = true;
                  }

                  if (IpAddressComponent.this.tab) {
                     this.setNextFocus(this);
                     IpAddressComponent.this.tab = false;
                  }

                  super.insertString(var1, var2, var3);
               }
            }
         }
      }

      private void setNextFocus(IpAddressComponent.IpTextDocument var1) {
         for (int var2 = 0; var2 < IpAddressComponent.this.textVec.size() - 1; var2++) {
            if (((JTextField)IpAddressComponent.this.textVec.elementAt(var2)).getDocument() == this) {
               ((JTextField)IpAddressComponent.this.textVec.elementAt(var2 + 1)).requestFocus();
               return;
            }
         }
      }

      public void remove(int var1, int var2) throws BadLocationException {
         IpAddressComponent.this.length = IpAddressComponent.this.length - 1;
         super.remove(var1, var2);
      }
   }
}
