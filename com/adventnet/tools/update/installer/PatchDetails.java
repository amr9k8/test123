package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.Serializable;
import java.util.Properties;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.border.BevelBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;

public class PatchDetails extends JDialog implements ParameterChangeListener {
   private boolean initialized = false;
   private Applet applet = null;
   private String localePropertiesFileName = "UpdateManagerResources";
   static BuilderResourceBundle resourceBundle = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel mainPanel = null;
   JButton closeButton = null;
   JTabbedPane tabbedPane = null;
   JPanel General = null;
   JLabel JLabel1 = null;
   JLabel patchNameLabel = null;
   JLabel JLabel3 = null;
   JLabel descLabel = null;
   JSeparator JSeparator1 = null;
   JLabel JLabel5 = null;
   JLabel sizeLabel = null;
   JLabel JLabel7 = null;
   JLabel dateLabel = null;
   JSeparator JSeparator2 = null;
   JPanel JPanel2 = null;
   JLabel JLabel8 = null;
   JLabel readMeLable = null;
   JScrollPane JScrollPane1 = null;
   JTextArea logsTextArea = null;
   private ParameterObject po = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   private String title = null;
   private String readMeUrl = null;
   JPanel readMePanel = null;

   @Override
   public void setVisible(boolean bl) {
      if (bl) {
         this.init();
         this.start();
      } else {
         this.stop();
      }

      super.setVisible(bl);
   }

   public void stop() {
      if (this.running) {
         this.running = false;
      }
   }

   public void start() {
      if (!this.running) {
         this.running = true;
      }
   }

   public void init() {
      if (this.getParameter("RESOURCE_PROPERTIES") != null) {
         this.localePropertiesFileName = this.getParameter("RESOURCE_PROPERTIES");
      }

      resourceBundle = Utility.getBundle(this.localePropertiesFileName, this.getParameter("RESOURCE_LOCALE"), this.applet);
      if (!this.initialized) {
         this.setSize(this.getPreferredSize().width + 517, this.getPreferredSize().height + 584);
         this.setTitle(resourceBundle.getString("Patch Details - Update Manager"));
         Container container = this.getContentPane();
         container.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus(resourceBundle.getString("Error in init method"), var3);
         }

         this.initialized = true;
         if (this.title != null) {
            super.setTitle(this.title);
         }
      }
   }

   public String getParameter(String input) {
      if (this.po != null && this.po.getParameter(input) != null) {
         return (String)this.po.getParameter(input);
      } else {
         String value = null;
         if (this.applet != null) {
            value = this.applet.getParameter(input);
         } else {
            value = (String)Utility.getParameter(input);
         }

         if (value == null) {
            if (input.equals("RESOURCE_LOCALE")) {
               value = "en_US";
            }

            if (input.equals("RESOURCE_PROPERTIES")) {
               value = "UpdateManagerResources";
            }
         }

         return value;
      }
   }

   public void setUpProperties() {
      this.setSize(new Dimension(500, 500));

      try {
         this.closeButton.setHorizontalTextPosition(4);
         this.closeButton.setMnemonic(67);
         this.closeButton.setText(resourceBundle.getString("Close"));
      } catch (Exception var14) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.closeButton, var14);
      }

      this.closeButton.setFont(UpdateManagerUtil.getFont());
      this.tabbedPane.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel1.setHorizontalAlignment(2);
         this.JLabel1.setForeground(new Color(-16777216));
         this.JLabel1.setHorizontalTextPosition(4);
         this.JLabel1.setText(resourceBundle.getString("Service Pack Name:"));
      } catch (Exception var13) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel1, var13);
      }

      this.JLabel1.setFont(UpdateManagerUtil.getFont());

      try {
         this.patchNameLabel.setHorizontalAlignment(2);
         this.patchNameLabel.setForeground(new Color(-16777216));
         this.patchNameLabel.setHorizontalTextPosition(4);
         this.patchNameLabel.setText(resourceBundle.getString("Service Pack"));
      } catch (Exception var12) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.patchNameLabel, var12);
      }

      this.patchNameLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel3.setHorizontalAlignment(2);
         this.JLabel3.setForeground(new Color(-16777216));
         this.JLabel3.setHorizontalTextPosition(4);
         this.JLabel3.setText(resourceBundle.getString("Description:"));
      } catch (Exception var11) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel3, var11);
      }

      this.JLabel3.setFont(UpdateManagerUtil.getFont());

      try {
         this.descLabel.setHorizontalAlignment(2);
         this.descLabel.setForeground(new Color(-16777216));
         this.descLabel.setHorizontalTextPosition(4);
         this.descLabel.setText(resourceBundle.getString("A One line Description about the Patch Goes here..."));
      } catch (Exception var10) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.descLabel, var10);
      }

      this.descLabel.setFont(UpdateManagerUtil.getFont());
      if (this.readMeUrl != null) {
         try {
            this.JLabel8.setHorizontalAlignment(2);
            this.JLabel8.setForeground(new Color(-16777216));
            this.JLabel8.setHorizontalTextPosition(4);
            this.JLabel8.setText(resourceBundle.getString("Readme:"));
         } catch (Exception var9) {
            this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel3, var9);
         }

         this.JLabel8.setFont(UpdateManagerUtil.getFont());

         try {
            this.readMeLable.setHorizontalAlignment(2);
            this.readMeLable.setForeground(new Color(-16777216));
            this.readMeLable.setHorizontalTextPosition(4);
            this.readMeLable.setText(resourceBundle.getString("Read me url"));
         } catch (Exception var8) {
            this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.descLabel, var8);
         }

         this.readMeLable.setFont(UpdateManagerUtil.getFont());
      }

      try {
         this.JLabel5.setHorizontalAlignment(2);
         this.JLabel5.setForeground(new Color(-16777216));
         this.JLabel5.setHorizontalTextPosition(4);
         this.JLabel5.setText(resourceBundle.getString("Service Pack Size:"));
      } catch (Exception var7) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel5, var7);
      }

      this.JLabel5.setFont(UpdateManagerUtil.getFont());

      try {
         this.sizeLabel.setHorizontalAlignment(2);
         this.sizeLabel.setForeground(new Color(-16777216));
         this.sizeLabel.setHorizontalTextPosition(4);
         this.sizeLabel.setText(resourceBundle.getString("6.77 MB"));
      } catch (Exception var6) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.sizeLabel, var6);
      }

      this.sizeLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JLabel7.setHorizontalAlignment(2);
         this.JLabel7.setForeground(new Color(-16777216));
         this.JLabel7.setHorizontalTextPosition(4);
         this.JLabel7.setText(resourceBundle.getString("Installation Time:"));
      } catch (Exception var5) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JLabel7, var5);
      }

      this.JLabel7.setFont(UpdateManagerUtil.getFont());

      try {
         this.dateLabel.setHorizontalAlignment(2);
         this.dateLabel.setForeground(new Color(-16777216));
         this.dateLabel.setHorizontalTextPosition(4);
         this.dateLabel.setText(resourceBundle.getString("Thursday, April 25, 2002"));
      } catch (Exception var4) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.dateLabel, var4);
      }

      this.dateLabel.setFont(UpdateManagerUtil.getFont());

      try {
         this.JPanel2
            .setBorder(
               new TitledBorder(
                  new LineBorder(new Color(-16777216), 1), resourceBundle.getString("Installed files"), 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)
               )
            );
      } catch (Exception var3) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.JPanel2, var3);
      }

      this.JPanel2
         .setBorder(
            new TitledBorder(
               new LineBorder(new Color(-16777216), 1), resourceBundle.getString("Installed files."), 0, 0, UpdateManagerUtil.getFont(), new Color(-16777216)
            )
         );

      try {
         this.logsTextArea.setWrapStyleWord(true);
         this.logsTextArea.setBorder(new BevelBorder(1));
         this.logsTextArea.setLineWrap(true);
         this.logsTextArea.setCaretColor(new Color(-16776961));
         this.logsTextArea.setEditable(false);
      } catch (Exception var2) {
         this.showStatus(resourceBundle.getString("Exception while setting properties for bean ") + this.logsTextArea, var2);
      }
   }

   public void initVariables() {
      if (this.po == null) {
         this.po = new ParameterObject();
      }

      this.Top = new JPanel();
      this.mainPanel = new JPanel();
      this.closeButton = new JButton();
      this.tabbedPane = new JTabbedPane();
      this.General = new JPanel();
      this.JLabel1 = new JLabel();
      this.patchNameLabel = new JLabel();
      this.JLabel3 = new JLabel();
      this.descLabel = new JLabel();
      this.JSeparator1 = new JSeparator();
      this.JLabel5 = new JLabel();
      this.sizeLabel = new JLabel();
      this.JLabel7 = new JLabel();
      this.dateLabel = new JLabel();
      this.JSeparator2 = new JSeparator();
      this.JPanel2 = new JPanel();
      this.JScrollPane1 = new JScrollPane();
      this.logsTextArea = new JTextArea();
      this.initializeParameters();
      this.JLabel8 = new JLabel();
      this.readMeLable = new JLabel();
      this.readMePanel = new JPanel();
   }

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 10, 5, 10);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.Top.add(this.mainPanel, this.cons);
      this.mainPanel.setLayout(new FlowLayout(1, 5, 5));
      this.mainPanel.add(this.closeButton);
      this.inset = new Insets(10, 10, 5, 10);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.Top.add(this.tabbedPane, this.cons);
      this.tabbedPane.addTab(resourceBundle.getString("General"), null, this.General, null);
      this.General.setLayout(new GridBagLayout());
      this.inset = new Insets(20, 20, 5, 5);
      this.setConstraints(0, 0, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.JLabel1, this.cons);
      this.inset = new Insets(20, 5, 5, 10);
      this.setConstraints(1, 0, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.patchNameLabel, this.cons);
      this.inset = new Insets(5, 20, 5, 5);
      this.setConstraints(0, 1, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.JLabel3, this.cons);
      this.inset = new Insets(5, 5, 5, 10);
      this.setConstraints(1, 1, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.descLabel, this.cons);
      this.inset = new Insets(5, 20, 5, 5);
      this.setConstraints(0, 2, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.JLabel8, this.cons);
      this.inset = new Insets(5, 5, 5, 10);
      this.setConstraints(1, 2, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.readMeLable, this.cons);
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(0, 3, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.JSeparator1, this.cons);
      this.inset = new Insets(5, 20, 5, 5);
      this.setConstraints(0, 4, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.JLabel5, this.cons);
      this.inset = new Insets(5, 5, 5, 10);
      this.setConstraints(1, 4, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.sizeLabel, this.cons);
      this.inset = new Insets(5, 20, 5, 5);
      this.setConstraints(0, 5, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.JLabel7, this.cons);
      this.inset = new Insets(5, 5, 5, 10);
      this.setConstraints(1, 5, 1, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.dateLabel, this.cons);
      this.inset = new Insets(5, 5, 5, 5);
      this.setConstraints(0, 6, 2, 1, 0.0, 0.0, 10, 2, this.inset, 0, 0);
      this.General.add(this.JSeparator2, this.cons);
      this.inset = new Insets(5, 10, 10, 10);
      this.setConstraints(0, 7, 2, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.General.add(this.JPanel2, this.cons);
      this.JPanel2.setLayout(new GridBagLayout());
      this.inset = new Insets(7, 7, 7, 7);
      this.setConstraints(0, 0, 1, 1, 0.2, 0.1, 10, 1, this.inset, 0, 0);
      this.JPanel2.add(this.JScrollPane1, this.cons);
      this.JScrollPane1.getViewport().add(this.logsTextArea);
   }

   public void setUpConnections() {
      PatchDetails.closeButton_mainPanel_conn closeButton_mainPanel_conn1 = new PatchDetails.closeButton_mainPanel_conn();
      this.closeButton.addActionListener(closeButton_mainPanel_conn1);
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   public PatchDetails() {
      this.pack();
   }

   public PatchDetails(Applet applet) {
      this.applet = applet;
      this.pack();
      this.setDefaultCloseOperation(2);
   }

   public void setProperties(Properties props) {
      if (this.po != null) {
         this.po.setParameters(props);
      }
   }

   @Override
   public void setParameterObject(ParameterObject paramObj) {
      this.po = paramObj;
   }

   private void initializeParameters() {
      if (this.po != null) {
         this.po.addParameterChangeListener(this);
      }
   }

   @Override
   public void destroy() {
      if (this.po != null) {
         this.po.removeParameterChangeListener(this);
      }
   }

   @Override
   public void parameterChanged(ParameterObject paramObj) {
   }

   public void setConstraints(int x, int y, int width, int height, double wtX, double wtY, int anchor, int fill, Insets inset, int padX, int padY) {
      this.cons.gridx = x;
      this.cons.gridy = y;
      this.cons.gridwidth = width;
      this.cons.gridheight = height;
      this.cons.weightx = wtX;
      this.cons.weighty = wtY;
      this.cons.anchor = anchor;
      this.cons.fill = fill;
      this.cons.insets = inset;
      this.cons.ipadx = padX;
      this.cons.ipady = padY;
   }

   public PatchDetails(JFrame owner) {
      super((Frame)owner);
      this.pack();
   }

   public void setDialogTitle(String s) {
      this.title = s;
   }

   public void showCornered() {
      Point pt = new Point(30, 30);
      Toolkit toolkit = Toolkit.getDefaultToolkit();
      Dimension dim = toolkit.getScreenSize();
      int total = (int)dim.getWidth();
      int ori = pt.x + 500;
      if (ori > total) {
         int diff = ori - total;
         pt.x -= diff;
         this.setLocation(pt);
      } else {
         this.setLocation(pt);
      }

      this.setVisible(true);
   }

   public void setPatchReadMeUrl(String url) {
      this.readMeUrl = url;
   }

   class closeButton_mainPanel_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         PatchDetails.this.setVisible(false);
      }
   }
}
