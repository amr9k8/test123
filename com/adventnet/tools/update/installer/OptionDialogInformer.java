package com.adventnet.tools.update.installer;

import java.awt.Component;
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.Window;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

public class OptionDialogInformer implements OptionDialogConstants {
   private Component comp;
   private String errMsg = null;
   private String detMsg = null;
   public OptionDialog dlg;
   public String dlgTitle;
   private int dialogType = 0;
   private int dialogOption;
   private JTextComponent componentInside;
   private boolean detailsNeeded = true;
   private ImageIcon errorIcon = null;
   private ImageIcon warnIcon = null;
   private ImageIcon informIcon = null;
   private BuilderResourceBundle myBundle = null;

   public OptionDialogInformer() {
      this(null);
   }

   public OptionDialogInformer(BuilderResourceBundle bundle) {
      this.dlgTitle = new String("");
      this.setResourceBundle(bundle);
   }

   public void setDetailsNeeded(boolean arg) {
      this.detailsNeeded = arg;
      if (this.dlg != null) {
         this.dlg.setDetailsNeeded(arg);
      }
   }

   public boolean getDetailsNeeded() {
      return this.detailsNeeded;
   }

   public void setUserComponent(JTextComponent component) {
      this.componentInside = component;
      if (this.dlg != null) {
         this.dlg.setTextComponent(component);
      }
   }

   public JTextComponent getUserComponent() {
      return this.componentInside;
   }

   public void setDialogOption(int arg) {
      this.dialogOption = arg;
      if (this.dlg != null) {
         this.dlg.setOption(arg);
      }
   }

   public int getDialogOption() {
      return this.dialogOption;
   }

   public Component getComponent() {
      return this.comp;
   }

   public void setComponent(Component compArg) {
      this.comp = compArg;
   }

   public void setDialogTitle(String title) {
      this.dlgTitle = title;
      if (this.dlg != null) {
         this.dlg.setTitle(title);
      }
   }

   public String getDialogTitle() {
      return this.dlgTitle;
   }

   private void initialize(boolean modal) {
      Window win = null;
      if (this.comp != null) {
         win = SwingUtilities.windowForComponent(this.comp);
      }

      if (win instanceof Frame) {
         if (this.myBundle != null) {
            this.dlg = new OptionDialog((Frame)win, this.dlgTitle, modal, this.myBundle);
         } else {
            this.dlg = new OptionDialog((Frame)win, this.dlgTitle, modal);
         }
      } else if (win instanceof Dialog) {
         if (this.myBundle != null) {
            this.dlg = new OptionDialog((Dialog)win, this.dlgTitle, modal, this.myBundle);
         } else {
            this.dlg = new OptionDialog((Dialog)win, this.dlgTitle, modal);
         }
      } else if (this.myBundle != null) {
         this.dlg = new OptionDialog((Frame)null, this.dlgTitle, modal, this.myBundle);
      } else {
         this.dlg = new OptionDialog((Frame)null, this.dlgTitle, modal);
      }

      this.dlg.setDetailsNeeded(this.detailsNeeded);
      this.dlg.setTextComponent(this.componentInside);
      this.dlg.setOption(this.dialogOption);
      this.dlg.setTitle(this.dlgTitle);
      this.dlg.setMessage(this.errMsg);
      this.dlg.setDetailedMessage(this.detMsg);
      if (this.errorIcon != null) {
         this.dlg.setErrorIcon(this.errorIcon);
      }

      if (this.warnIcon != null) {
         this.dlg.setWarnIcon(this.warnIcon);
      }

      if (this.informIcon != null) {
         this.dlg.setInformIcon(this.informIcon);
      }

      this.dlg.setDialogType(this.dialogType);
   }

   public void showOptionDialog() {
      this.initialize(true);
      this.dlg.setLocationRelativeTo(this.comp);
      this.dlg.setVisible(true);
   }

   public int getClickedState() {
      return this.dlg != null ? this.dlg.getClickedState() : -1;
   }

   public void showOKDetailsOptionDialog(Window owner, String title, String message, JTextComponent comp) {
      this.showOKDetailsOptionDialog(owner, title, message, comp, null);
   }

   public void showOKDetailsOptionDialog(Window owner, String title, String message, JTextComponent comp, BuilderResourceBundle bundle) {
      this.dlgTitle = title;
      this.errMsg = message;
      this.dialogOption = 0;
      this.dialogType = 1;
      this.setComponent(owner);
      this.setResourceBundle(bundle);
      this.initialize(false);
      this.dlg.setTitle(title);
      this.dlg.setMessage(message);
      this.dlg.setDetailedMessage(comp.getText());
      this.dlg.setTextComponent(comp);
      this.dlg.setLocationRelativeTo(owner);
      this.dlg.setVisible(true);
   }

   public int showOptionDialog(Window modalcomp, String title, String message, String detailsInside) {
      return this.showOptionDialog(modalcomp, title, message, detailsInside, null);
   }

   public int showOptionDialog(Window modalcomp, String title, String message, String detailsInside, BuilderResourceBundle bundle) {
      JTextArea area = new JTextArea();
      area.setEditable(false);
      area.setLineWrap(true);
      area.setWrapStyleWord(true);
      this.setResourceBundle(bundle);
      return this.showOptionDialog(modalcomp, title, 2, 1, message, detailsInside, null, area);
   }

   public int showOptionDialog(Window win, String title, String message, ImageIcon icon, JTextComponent component) {
      return this.showOptionDialog(win, title, message, icon, component, null);
   }

   public int showOptionDialog(Window win, String title, String message, ImageIcon icon, JTextComponent component, BuilderResourceBundle bundle) {
      this.setResourceBundle(bundle);
      return this.showOptionDialog(win, title, 2, 1, message, component.getText(), icon, component);
   }

   public int showOptionDialog(Window win, String title, int option, int dialogType, String message, JTextComponent component) {
      return this.showOptionDialog(win, title, option, dialogType, message, component, null);
   }

   public int showOptionDialog(Window win, String title, int option, int dialogType, String message, JTextComponent component, BuilderResourceBundle bundle) {
      this.setResourceBundle(bundle);
      return this.showOptionDialog(win, title, option, dialogType, message, component.getText(), null, component);
   }

   public int showOptionDialog(Window win, String title, int option, String message, String detailsInside, ImageIcon imgIcon) {
      return this.showOptionDialog(win, title, option, message, detailsInside, imgIcon, null);
   }

   public int showOptionDialog(Window win, String title, int option, String message, String detailsInside, ImageIcon imgIcon, BuilderResourceBundle bundle) {
      JTextArea area = new JTextArea();
      area.setEditable(false);
      area.setLineWrap(true);
      area.setWrapStyleWord(true);
      this.setResourceBundle(bundle);
      return this.showOptionDialog(win, title, option, 1, message, detailsInside, imgIcon, area);
   }

   public int showOptionDialog(Window win, String title, int option, int dialogType, String message, String detailsInside) {
      return this.showOptionDialog(win, title, option, dialogType, message, detailsInside, null);
   }

   public int showOptionDialog(Window win, String title, int option, int dialogType, String message, String detailsInside, BuilderResourceBundle bundle) {
      JTextArea area = new JTextArea();
      area.setEditable(false);
      area.setLineWrap(true);
      area.setWrapStyleWord(true);
      this.setResourceBundle(bundle);
      return this.showOptionDialog(win, title, option, dialogType, message, detailsInside, null, area);
   }

   public int showOptionDialog(Window win, String title, int option, String message, ImageIcon imgIcon, JTextComponent comp) {
      return this.showOptionDialog(win, title, option, message, imgIcon, comp, null);
   }

   public int showOptionDialog(Window win, String title, int option, String message, ImageIcon imgIcon, JTextComponent comp, BuilderResourceBundle bundle) {
      this.setResourceBundle(bundle);
      return this.showOptionDialog(win, title, option, 1, message, comp.getText(), imgIcon, comp);
   }

   private int showOptionDialog(
      Window win, String title, int option, int dialogType, String message, String detailsInside, ImageIcon imgIcon, JTextComponent component
   ) {
      OptionDialog dialog = null;
      if (win == null) {
         win = JOptionPane.getRootFrame();
      }

      if (win instanceof Dialog) {
         if (this.myBundle != null) {
            dialog = new OptionDialog((Dialog)win, title, true, this.myBundle);
         } else {
            dialog = new OptionDialog((Dialog)win, title, true);
         }
      } else if (win instanceof Frame) {
         if (this.myBundle != null) {
            dialog = new OptionDialog((Frame)win, title, true, this.myBundle);
         } else {
            dialog = new OptionDialog((Frame)win, title, true);
         }
      } else if (this.myBundle != null) {
         dialog = new OptionDialog(this.myBundle);
      } else {
         dialog = new OptionDialog();
      }

      if (imgIcon != null) {
         dialog.setLableIcon(imgIcon);
      } else {
         dialog.setDialogType(dialogType);
      }

      dialog.setTitle(title);
      dialog.setMessage(message);
      dialog.setTextComponent(component);
      if (detailsInside == null) {
         dialog.setDetailsNeeded(false);
      } else {
         dialog.setDetailedMessage(detailsInside);
      }

      dialog.setOption(option);
      dialog.setLocationRelativeTo(win);
      dialog.setVisible(true);
      return dialog.getClickedState();
   }

   public void disposeDialog() {
      this.dlg.setVisible(false);
      this.dlg.dispose();
   }

   public void setMessage(String err) {
      this.errMsg = err;
      if (this.dlg != null) {
         this.dlg.setMessage(this.errMsg);
      }
   }

   public String getMessage() {
      return this.errMsg;
   }

   public void setDetailedMessage(String msg) {
      this.detMsg = msg;
      if (this.dlg != null) {
         this.dlg.setDetailedMessage(msg);
      }
   }

   public String getDetailedMessage() {
      return this.detMsg;
   }

   public void setDialogType(int i) {
      this.dialogType = i;
      if (this.dlg != null) {
         this.dlg.setDialogType(this.dialogType);
      }
   }

   public int getDialogType() {
      return this.dialogType;
   }

   public ImageIcon getErrorIcon() {
      return this.dlg != null ? this.dlg.getErrorIcon() : null;
   }

   public void setErrorIcon(ImageIcon errorIconArg) {
      this.errorIcon = errorIconArg;
      if (this.dlg != null && errorIconArg != null) {
         this.dlg.setErrorIcon(errorIconArg);
      }
   }

   public ImageIcon getWarnIcon() {
      return this.dlg != null ? this.dlg.getWarnIcon() : null;
   }

   public void setWarnIcon(ImageIcon warnIconArg) {
      this.warnIcon = warnIconArg;
      if (this.dlg != null && warnIconArg != null) {
         this.dlg.setWarnIcon(warnIconArg);
      }
   }

   public ImageIcon getInformIcon() {
      return this.dlg != null ? this.dlg.getInformIcon() : null;
   }

   public void setInformIcon(ImageIcon informIconArg) {
      this.informIcon = informIconArg;
      if (this.dlg != null && informIconArg != null) {
         this.dlg.setInformIcon(informIconArg);
      }
   }

   @Override
   public String toString() {
      String dlgType = null;
      if (this.dialogType == 0) {
         dlgType = "OK_DETAILS";
      } else if (this.dialogType == 1) {
         dlgType = "OK_CANCEL_DETAILS";
      } else if (this.dialogType == 2) {
         dlgType = "YES_NO_DETAILS";
      } else if (this.dialogType == 3) {
         dlgType = "YES_NO_CANCEL_DETAILS";
      }

      return "Error Icon="
         + this.errorIcon
         + ",Warning Icon="
         + this.warnIcon
         + ",Inform Icon="
         + this.informIcon
         + ",Message="
         + this.errMsg
         + ",Detailed Message="
         + this.errMsg
         + ",Dialog Type="
         + dlgType;
   }

   public void setResourceBundle(BuilderResourceBundle bundle) {
      if (bundle != null) {
         this.myBundle = bundle;
      }
   }
}
