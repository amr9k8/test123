package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.text.JTextComponent;

public class OptionDialog extends JDialog implements ActionListener, WindowListener, OptionDialogConstants {
   private JButton btnYes;
   private JButton btnNo;
   private JButton btnCancel;
   private JButton btnDetails;
   private JPanel detailsPanel;
   private JScrollPane scroll;
   private Container container;
   private JPanel scrollPanel;
   private JLabel lblicon;
   private JTextArea txtmsg;
   private JTextArea text;
   private JTextComponent textComponent;
   private ImageIcon errorIcon;
   private ImageIcon warnIcon;
   private ImageIcon informIcon;
   private int dialogType = 0;
   private String errMsg;
   private String detMsg;
   private GridBagLayout g;
   private GridBagConstraints ct;
   private JPanel btnPanel;
   private int dialogOption;
   private int clickedState = -1;
   private Dimension dialogSize;
   private int componentSize;
   private boolean detailsNeeded = true;
   private BuilderResourceBundle myBundle = null;

   public OptionDialog() {
      this((Frame)null, "", false);
   }

   public OptionDialog(BuilderResourceBundle bundle) {
      this((Frame)null, "", false, bundle);
   }

   public OptionDialog(Frame owner, String title, boolean modal) {
      this(owner, title, modal, null);
   }

   public OptionDialog(Frame owner, String title, boolean modal, BuilderResourceBundle bundle) {
      super(owner, title, modal);
      this.myBundle = bundle;
      this.doInit();
   }

   public OptionDialog(Dialog owner, String title, boolean modal) {
      this(owner, title, modal, null);
   }

   public OptionDialog(Dialog owner, String title, boolean modal, BuilderResourceBundle bundle) {
      super(owner, title, modal);
      this.myBundle = bundle;
      this.doInit();
   }

   public OptionDialog(Dialog owner, boolean modal, String title, String message, String detailsInside) {
      super(owner, title, modal);
      this.doInit();
      this.setMessage(message);
      this.setDetailedMessage(detailsInside);
   }

   public OptionDialog(Dialog owner, boolean modal, String title, String message, JTextComponent comp) {
      super(owner, title, modal);
      this.doInit();
      this.setMessage(message);
      this.setTextComponent(comp);
   }

   public OptionDialog(Dialog owner, boolean modal, String title, int option, int dialogType, String message, String detailsInside) {
      super(owner, title, modal);
      this.doInit();
      this.setDialogType(dialogType);
      this.setMessage(message);
      this.setDetailedMessage(detailsInside);
      this.setOption(option);
   }

   public OptionDialog(Frame owner, boolean modal, String title, String message, String detailsInside) {
      super(owner, title, modal);
      this.doInit();
      this.setMessage(message);
      this.setDetailedMessage(detailsInside);
   }

   public OptionDialog(Frame owner, boolean modal, String title, String message, JTextComponent comp) {
      super(owner, title, modal);
      this.doInit();
      this.setMessage(message);
      this.setTextComponent(comp);
   }

   public OptionDialog(Frame owner, boolean modal, String title, int option, int dialogType, String message, String detailsInside) {
      super(owner, title, modal);
      this.doInit();
      this.setDialogType(dialogType);
      this.setMessage(message);
      this.setDetailedMessage(detailsInside);
      this.setOption(option);
   }

   public void doInit() {
      this.errorIcon = new ImageIcon();
      this.warnIcon = new ImageIcon();
      this.informIcon = new ImageIcon();
      this.setInformIcon(Utility.findImage("com/adventnet/tools/update/installer/images/info.png", null, true));
      this.setWarnIcon(Utility.findImage("com/adventnet/tools/update/installer/images/warning.png", null, true));
      this.setErrorIcon(Utility.findImage("com/adventnet/tools/update/installer/images/error.png", null, true));
      this.dialogSize = new Dimension();
      this.lblicon = new JLabel("");
      this.errMsg = new String();
      this.detMsg = new String();
      this.btnDetails = new JButton(this.getString("Details >>"));
      this.btnDetails.setFont(UpdateManagerUtil.getFont());
      this.btnYes = new JButton(this.getString("Yes"));
      this.btnYes.setFont(UpdateManagerUtil.getFont());
      this.btnCancel = new JButton(this.getString("Cancel"));
      this.btnCancel.setFont(UpdateManagerUtil.getFont());
      this.btnNo = new JButton(this.getString("No"));
      this.btnNo.setFont(UpdateManagerUtil.getFont());
      this.text = new JTextArea();
      this.text.setEditable(false);
      this.text.setOpaque(false);
      this.text.setBackground(this.getBackground());
      this.text.setLineWrap(true);
      this.text.setWrapStyleWord(true);
      this.txtmsg = new JTextArea();
      this.txtmsg.setEditable(false);
      this.txtmsg.setBackground(this.getBackground());
      this.txtmsg.setOpaque(false);
      this.txtmsg.setPreferredSize(new Dimension(5, 10));
      this.txtmsg.setLineWrap(true);
      this.txtmsg.setWrapStyleWord(true);
      this.detailsPanel = new JPanel(new BorderLayout());
      this.detailsPanel.setOpaque(true);
      this.btnYes.addActionListener(this);
      this.btnDetails.addActionListener(this);
      this.btnCancel.addActionListener(this);
      this.btnNo.addActionListener(this);
      this.scrollPanel = new JPanel(new BorderLayout());
      this.addWindowListener(this);
      this.setDialogSize(new Dimension(462, 135));
      this.setComponentHeight(286);
      this.setResizable(false);
      this.addComp();
      this.setDialogType(1);
      this.setTextComponent(this.text);
      this.setMessage("");
      this.setDetailedMessage("");
      this.setOption(0);
   }

   public void setDetailsNeeded(boolean arg) {
      this.detailsNeeded = arg;
      this.setOption(this.getOption());
   }

   public boolean getDetailsNeeded() {
      return this.detailsNeeded;
   }

   public void setTextComponent(JTextComponent textArg) {
      if (textArg != null) {
         this.textComponent = textArg;
         this.scroll = new JScrollPane(this.getTextComponent());
         this.scroll.setVerticalScrollBarPolicy(22);
         this.scrollPanel.add(this.scroll, "Center");
         this.setDetailedMessage(this.getDetailedMessage());
      }
   }

   public JTextComponent getTextComponent() {
      return this.textComponent;
   }

   public JScrollPane getUserComponent() {
      return this.scroll;
   }

   public void setComponentHeight(int height) {
      this.componentSize = height;
   }

   public int getComponentHeight() {
      return this.componentSize;
   }

   public void setDialogSize(Dimension dim) {
      this.dialogSize = dim;
      this.setSize(dim);
   }

   public Dimension getDialogSize() {
      return this.getSize();
   }

   @Override
   public void windowClosing(WindowEvent e) {
      this.btnDetails.setText(this.getString("Details >>"));
      this.container.remove(this.detailsPanel);
      this.container.repaint();
      this.setSize(this.getDialogSize());
      this.validate();
      this.hideDialog(3);
   }

   public int getClickedState() {
      return this.clickedState;
   }

   @Override
   public void windowOpened(WindowEvent e) {
   }

   @Override
   public void windowActivated(WindowEvent e) {
   }

   @Override
   public void windowIconified(WindowEvent e) {
   }

   @Override
   public void windowDeiconified(WindowEvent e) {
   }

   @Override
   public void windowDeactivated(WindowEvent e) {
   }

   @Override
   public void windowClosed(WindowEvent e) {
      this.hideDialog(3);
      this.btnDetails.setText(this.getString("Details >>"));
      this.container.remove(this.detailsPanel);
      this.setSize(this.getDialogSize());
      this.validate();
   }

   @Override
   public void actionPerformed(ActionEvent e) {
      if (e.getSource() == this.btnDetails) {
         if (this.btnDetails.getText() == this.getString("Details >>")) {
            this.container.add(this.detailsPanel, "Center");
            this.btnDetails.setText(this.getString("<< Details"));
            this.setSize((int)this.getDialogSize().getWidth(), this.getComponentHeight());
            this.validate();
         } else {
            this.btnDetails.setText(this.getString("Details >>"));
            this.container.remove(this.detailsPanel);
            this.setSize((int)this.getDialogSize().getWidth(), (int)this.dialogSize.getHeight());
            this.validate();
         }
      } else if (e.getSource() == this.btnYes) {
         this.hideDialog(1);
      } else if (e.getSource() == this.btnNo) {
         this.hideDialog(2);
      } else if (e.getSource() == this.btnCancel) {
         this.hideDialog(3);
      }
   }

   public void addComp() {
      this.g = new GridBagLayout();
      this.ct = new GridBagConstraints();
      this.btnPanel = new JPanel();
      this.btnPanel.setLayout(this.g);
      this.scrollPanel.setBorder(BorderFactory.createMatteBorder(10, 10, 10, 10, this.getBackground()));
      this.detailsPanel.add(new JSeparator(), "North");
      this.detailsPanel.add(this.scrollPanel, "Center");
      this.container = this.getContentPane();
      this.ct.gridx = 0;
      this.ct.gridy = 0;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 13;
      this.ct.weightx = 0.2;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 4;
      this.ct.ipadx = 4;
      this.ct.insets = new Insets(30, 10, 0, 10);
      this.g.setConstraints(this.lblicon, this.ct);
      this.btnPanel.add(this.lblicon);
      this.ct.gridx = 1;
      this.ct.gridy = 0;
      this.ct.gridwidth = 0;
      this.ct.gridheight = -1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.8;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(30, 0, 0, 10);
      this.g.setConstraints(this.txtmsg, this.ct);
      this.btnPanel.add(this.txtmsg);
      this.container.add(this.btnPanel, "North");
   }

   public void setOption(int arg) {
      this.dialogOption = arg;
      this.setUp();
   }

   public int getOption() {
      return this.dialogOption;
   }

   private void process() {
      Component[] comp = this.btnPanel.getComponents();

      for (int i = 0; i < comp.length; i++) {
         if (comp[i] instanceof JButton) {
            this.btnPanel.remove(comp[i]);
         }
      }

      this.btnPanel.validate();
   }

   private void setUp() {
      int state = this.getOption();
      switch (state) {
         case 0:
            this.process();
            this.yesDetails();
            this.btnYes.setText(this.getString("OK"));
            break;
         case 1:
            this.process();
            this.okCancelDetails();
            break;
         case 2:
            this.process();
            this.yesNoDetails();
            break;
         case 3:
            this.process();
            this.yesNoCancelDetails();
      }

      if (state > 4) {
         System.err.println(" No Such Option Available in the Optional Dialog ");
      }
   }

   private void yesDetails() {
      this.ct.gridx = 2;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 0;
      this.ct.anchor = 13;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(10, 10, 10, 5);
      this.g.setConstraints(this.btnYes, this.ct);
      this.btnPanel.add(this.btnYes);
      if (this.detailsNeeded) {
         this.ct.gridx = 3;
         this.ct.gridy = 1;
         this.ct.gridwidth = 1;
         this.ct.gridheight = 1;
         this.ct.fill = 0;
         this.ct.anchor = 10;
         this.ct.weightx = 0.0;
         this.ct.weighty = 0.0;
         this.ct.ipadx = 0;
         this.ct.ipady = 0;
         this.ct.insets = new Insets(10, 5, 10, 10);
         this.g.setConstraints(this.btnDetails, this.ct);
         this.btnPanel.add(this.btnDetails);
      }
   }

   private void yesNoDetails() {
      this.ct.gridx = 2;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(10, 80, 5, 5);
      this.g.setConstraints(this.btnYes, this.ct);
      this.btnPanel.add(this.btnYes);
      this.btnYes.setText(this.getString("Yes"));
      this.ct.gridx = 3;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(10, 0, 5, 5);
      this.g.setConstraints(this.btnNo, this.ct);
      this.btnPanel.add(this.btnNo);
      if (this.detailsNeeded) {
         this.ct.gridx = 4;
         this.ct.gridy = 1;
         this.ct.gridwidth = 1;
         this.ct.gridheight = 1;
         this.ct.fill = 1;
         this.ct.anchor = 10;
         this.ct.weightx = 0.1;
         this.ct.weighty = 0.0;
         this.ct.ipadx = 0;
         this.ct.ipady = 0;
         this.g.setConstraints(this.btnDetails, this.ct);
         this.btnPanel.add(this.btnDetails);
      }
   }

   private void okCancelDetails() {
      this.ct.gridx = 2;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(10, 80, 5, 5);
      this.g.setConstraints(this.btnYes, this.ct);
      this.btnPanel.add(this.btnYes);
      this.btnYes.setText(this.getString("OK"));
      this.ct.gridx = 3;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(10, 0, 5, 5);
      this.g.setConstraints(this.btnCancel, this.ct);
      this.btnPanel.add(this.btnCancel);
      if (this.detailsNeeded) {
         this.ct.gridx = 4;
         this.ct.gridy = 1;
         this.ct.gridwidth = 1;
         this.ct.gridheight = 1;
         this.ct.fill = 1;
         this.ct.anchor = 10;
         this.ct.weightx = 0.1;
         this.ct.weighty = 0.0;
         this.ct.ipadx = 0;
         this.ct.ipady = 0;
         this.g.setConstraints(this.btnDetails, this.ct);
         this.btnPanel.add(this.btnDetails);
      }
   }

   private void yesNoCancelDetails() {
      this.ct.gridx = 2;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(10, 10, 5, 5);
      this.g.setConstraints(this.btnYes, this.ct);
      this.btnPanel.add(this.btnYes);
      this.btnYes.setText(this.getString("Yes"));
      this.ct.gridx = 3;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.ct.insets = new Insets(10, 0, 5, 5);
      this.g.setConstraints(this.btnNo, this.ct);
      this.btnPanel.add(this.btnNo);
      this.ct.gridx = 4;
      this.ct.gridy = 1;
      this.ct.gridwidth = 1;
      this.ct.gridheight = 1;
      this.ct.fill = 1;
      this.ct.anchor = 10;
      this.ct.weightx = 0.1;
      this.ct.weighty = 0.0;
      this.ct.ipadx = 0;
      this.ct.ipady = 0;
      this.g.setConstraints(this.btnCancel, this.ct);
      this.btnPanel.add(this.btnCancel);
      if (this.detailsNeeded) {
         this.ct.gridx = 5;
         this.ct.gridy = 1;
         this.ct.gridwidth = 1;
         this.ct.gridheight = 1;
         this.ct.fill = 1;
         this.ct.anchor = 10;
         this.ct.weightx = 0.1;
         this.ct.weighty = 0.0;
         this.ct.ipadx = 0;
         this.ct.ipady = 0;
         this.g.setConstraints(this.btnDetails, this.ct);
         this.btnPanel.add(this.btnDetails);
      }
   }

   public void setMessage(String err) {
      this.txtmsg.setText(err);
      this.errMsg = err;
   }

   public String getMessage() {
      return this.errMsg;
   }

   public void setDetailedMessage(String det) {
      if (this.textComponent != null) {
         this.detMsg = det;
         this.textComponent.setText(det);
      } else {
         this.textComponent = this.text;
      }
   }

   public String getDetailedMessage() {
      return this.detMsg;
   }

   public void setDialogType(int i) {
      this.dialogType = i;
      switch (i) {
         case 0:
            this.lblicon.setIcon(this.getWarnIcon());
            break;
         case 1:
            this.lblicon.setIcon(this.getErrorIcon());
            break;
         case 2:
            this.lblicon.setIcon(this.getInformIcon());
            break;
         default:
            this.lblicon.setIcon(this.errorIcon);
      }
   }

   void setLableIcon(ImageIcon icon) {
      if (this.lblicon != null) {
         this.lblicon.setIcon(icon);
      }
   }

   public int getDialogType() {
      return this.dialogType;
   }

   public ImageIcon getErrorIcon() {
      return this.errorIcon;
   }

   public void setErrorIcon(ImageIcon errorIconArg) {
      this.errorIcon = errorIconArg;
   }

   public ImageIcon getWarnIcon() {
      return this.warnIcon;
   }

   public void setWarnIcon(ImageIcon warnIconArg) {
      this.warnIcon = warnIconArg;
   }

   public ImageIcon getInformIcon() {
      return this.informIcon;
   }

   public void setInformIcon(ImageIcon informIconArg) {
      this.informIcon = informIconArg;
   }

   private void hideDialog(int state) {
      this.clickedState = state;
      this.setVisible(false);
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

      return super.toString()
         + ",Error Icon="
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

   private String getString(String key) {
      String ret = null;
      if (this.myBundle != null) {
         try {
            ret = this.myBundle.getString(key);
         } catch (Exception var4) {
         }
      }

      return ret != null && !ret.equals("") ? ret : key.trim();
   }
}
