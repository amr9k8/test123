package com.adventnet.tools.prevalent;

import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.Serializable;
import java.util.Properties;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.BevelBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.EtchedBorder;
import javax.swing.border.TitledBorder;

public class LUIFirstScreen extends JPanel implements MouseListener, ActionListener {
   private boolean initialized = false;
   private Applet applet = null;
   private boolean running = false;
   JPanel Top = null;
   JPanel JPanel1 = null;
   JTextField fileTextField = null;
   JButton browseButton = null;
   JTextArea JLabel1 = null;
   JPanel JPanel2 = null;
   JCheckBox oldCheckBox = null;
   JPanel JPanel11 = null;
   JLabel clickLabel = null;
   JLabel idLabel = null;
   JTextField mIDTextField = null;
   GridBagConstraints cons = new GridBagConstraints();
   Insets inset;
   IDDialog idDialog = null;

   public LUIFirstScreen() {
      this.init();
   }

   public LUIFirstScreen(Applet applet) {
      this.applet = applet;
      this.init();
   }

   public void init() {
      if (!this.initialized) {
         this.setPreferredSize(new Dimension(this.getPreferredSize().width + 569, this.getPreferredSize().height + 320));
         this.setSize(this.getPreferredSize());
         Container container = this;
         this.setLayout(new BorderLayout());

         try {
            this.initVariables();
            this.setUpGUI(container);
            this.setUpProperties();
            this.setUpConnections();
         } catch (Exception var3) {
            this.showStatus("Error in init method", var3);
         }

         this.initialized = true;
         if (LUtil.isTrialMacBased()) {
            this.setUniqueID();
         }
      }
   }

   public String getParameter(String input) {
      return null;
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

   public void setProperties(Properties props) {
   }

   public void setUpProperties() {
      try {
         this.Top.setBorder(new TitledBorder(new EtchedBorder(0), "Licensee Details", 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var10) {
         this.showStatus("Exception while setting properties for bean " + this.Top, var10);
      }

      try {
         this.Top
            .setBorder(new TitledBorder(new EtchedBorder(0), ToolsUtils.getString("Licensee Details"), 0, 0, new Font("Dialog", 0, 12), new Color(-16777216)));
      } catch (Exception var9) {
         this.showStatus("Exception while setting properties for bean " + this.Top, var9);
      }

      try {
         this.fileTextField.setHorizontalAlignment(2);
         this.fileTextField.setFont(new Font("SansSerif", 0, 12));
         this.fileTextField.setBorder(new BevelBorder(1));
      } catch (Exception var8) {
         this.showStatus("Exception while setting properties for bean " + this.fileTextField, var8);
      }

      try {
         this.browseButton.setText("Browse");
         this.browseButton.setFont(new Font("sansserif", 0, 12));
         this.browseButton.setBorder(new BevelBorder(0));
         this.browseButton.setPreferredSize(new Dimension(31, 21));
         this.browseButton.setMinimumSize(new Dimension(31, 21));
         this.browseButton.setMaximumSize(new Dimension(31, 21));
         this.browseButton.setMnemonic('r');
      } catch (Exception var7) {
         this.showStatus("Exception while setting properties for bean " + this.browseButton, var7);
      }

      this.browseButton.setText(ToolsUtils.getString("Browse"));

      try {
         this.JLabel1.setFont(new Font("SansSerif", 0, 12));
         this.JLabel1.setForeground(new Color(-16777216));
         this.JLabel1.setBackground(new Color(-3355444));
         this.JLabel1.setOpaque(false);
         this.JLabel1
            .setText(
               "Please enter the license file that you have obtained from AdventNet. It can either be an Evaluation user license file or a Registered user license file."
            );
         this.JLabel1.setWrapStyleWord(true);
         this.JLabel1.setDoubleBuffered(true);
         this.JLabel1.setLineWrap(true);
         this.JLabel1.setEditable(false);
      } catch (Exception var6) {
         this.showStatus("Exception while setting properties for bean " + this.JLabel1, var6);
      }

      this.JLabel1
         .setText(
            ToolsUtils.getString(
               "Please enter the license file that you have obtained from AdventNet. It can either be an Evaluation user license file or a Registered user license file."
            )
         );

      try {
         this.oldCheckBox.setFont(new Font("sansserif", 0, 12));
         this.oldCheckBox.setMinimumSize(new Dimension(10, 10));
         this.oldCheckBox.setText("If you have a license key,select this option and proceed.");
         this.oldCheckBox.setMnemonic('I');
      } catch (Exception var5) {
         this.showStatus("Exception while setting properties for bean " + this.oldCheckBox, var5);
      }

      this.oldCheckBox.setText(ToolsUtils.getString("If you have a license key,select this option and proceed."));
      if (LUtil.getBackwardSupport()) {
         this.oldCheckBox.setVisible(true);
      } else {
         this.oldCheckBox.setVisible(false);
      }

      try {
         this.clickLabel.setFont(new Font("SansSerif", 0, 12));
         this.clickLabel.setHorizontalTextPosition(4);
         this.clickLabel.setText("");
      } catch (Exception var4) {
         this.showStatus("Exception while setting properties for bean " + this.clickLabel, var4);
      }

      if (LUtil.isTrialMacBased()) {
         this.clickLabel.setIcon(Utility.findImage("./com/adventnet/tools/prevalent/images/licensehelp.png", this.applet, true));
         this.clickLabel.setCursor(Cursor.getPredefinedCursor(12));
         this.clickLabel.setForeground(Color.blue);
         this.clickLabel.addMouseListener(this);
      }

      try {
         this.idLabel.setEnabled(true);
         this.idLabel.setBorder(new EmptyBorder(0, 0, 0, 0));
         this.idLabel.setToolTipText("");
         this.idLabel.setBackground(new Color(-3355444));
         this.idLabel.setFont(new Font("sansserif", 0, 12));
         this.idLabel.setForeground(new Color(-16777216));
         this.idLabel.setHorizontalTextPosition(4);
         this.idLabel.setHorizontalAlignment(2);
      } catch (Exception var3) {
         this.showStatus("Exception while setting properties for bean " + this.idLabel, var3);
      }

      try {
         this.mIDTextField.setHorizontalAlignment(2);
         this.mIDTextField.setBorder(new BevelBorder(1));
         this.mIDTextField.setEnabled(true);
         this.mIDTextField.setEditable(false);
         this.mIDTextField.setBackground(new Color(-1));
         this.mIDTextField.setFont(new Font("sansserif", 0, 12));
      } catch (Exception var2) {
         this.showStatus("Exception while setting properties for bean " + this.mIDTextField, var2);
      }

      this.JPanel11.setPreferredSize(new Dimension(this.JPanel11.getPreferredSize().width + 218, this.JPanel11.getPreferredSize().height + 22));
      this.JPanel2.setPreferredSize(new Dimension(this.JPanel2.getPreferredSize().width + 254, this.JPanel2.getPreferredSize().height + 22));
      this.JPanel1.setPreferredSize(new Dimension(this.JPanel1.getPreferredSize().width + 35, this.JPanel1.getPreferredSize().height + 197));
      if (LUtil.isTrialMacBased()) {
         this.JPanel11.setVisible(true);
      } else {
         this.JPanel11.setVisible(false);
      }
   }

   public void initVariables() {
      this.Top = new JPanel();
      this.JPanel1 = new JPanel();
      this.fileTextField = new JTextField();
      this.browseButton = new JButton();
      this.JLabel1 = new JTextArea();
      this.JPanel2 = new JPanel();
      this.oldCheckBox = new JCheckBox();
      this.JPanel11 = new JPanel();
      this.clickLabel = new JLabel();
      this.idLabel = new JLabel();
      this.mIDTextField = new JTextField();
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

   public void setUpGUI(Container container) {
      container.add(this.Top, "Center");
      this.Top.setLayout(new BorderLayout(5, 5));
      this.Top.add(this.JPanel1, "Center");
      this.JPanel1.setLayout(new GridBagLayout());
      this.inset = new Insets(0, 20, 0, 0);
      this.setConstraints(0, 1, 1, 1, 0.1, 0.1, 10, 2, this.inset, 0, 0);
      this.JPanel1.add(this.fileTextField, this.cons);
      this.inset = new Insets(0, 5, 0, 0);
      this.setConstraints(1, 1, 1, 1, 0.0, 0.1, 10, 2, this.inset, 60, 6);
      this.JPanel1.add(this.browseButton, this.cons);
      this.inset = new Insets(20, 10, 5, 5);
      this.setConstraints(0, 0, 2, 1, 0.1, 0.0, 13, 2, this.inset, 0, 0);
      this.JPanel1.add(this.JLabel1, this.cons);
      this.Top.add(this.JPanel2, "South");
      this.JPanel2.setLayout(new GridBagLayout());
      this.inset = new Insets(5, 10, 5, 5);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.1, 15, 1, this.inset, 0, 0);
      this.JPanel2.add(this.oldCheckBox, this.cons);
      this.Top.add(this.JPanel11, "North");
      this.JPanel11.setLayout(new GridBagLayout());
      this.inset = new Insets(0, 10, 0, 0);
      this.setConstraints(2, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 0, 0);
      this.JPanel11.add(this.clickLabel, this.cons);
      this.inset = new Insets(0, 15, 0, 0);
      this.setConstraints(0, 0, 1, 1, 0.1, 0.0, 10, 2, this.inset, 0, 0);
      this.JPanel11.add(this.idLabel, this.cons);
      this.inset = new Insets(0, 0, 0, 10);
      this.setConstraints(1, 0, 1, 1, 0.0, 0.0, 10, 0, this.inset, 100, 0);
      this.JPanel11.add(this.mIDTextField, this.cons);
   }

   public void setUpConnections() {
      LUIFirstScreen.browseButton_fileTextField_conn browseButton_fileTextField_conn1 = new LUIFirstScreen.browseButton_fileTextField_conn();
      this.browseButton.addActionListener(browseButton_fileTextField_conn1);
      LUIFirstScreen.oldCheckBox_fileTextField_conn oldCheckBox_fileTextField_conn1 = new LUIFirstScreen.oldCheckBox_fileTextField_conn();
      this.oldCheckBox.addItemListener(oldCheckBox_fileTextField_conn1);
   }

   public void showStatus(String message) {
      System.out.println("Internal Error :" + message);
   }

   public void showStatus(String message, Exception ex) {
      System.out.println("Internal Error :" + message);
      ex.printStackTrace();
   }

   private JFrame getFrame() {
      return (JFrame)this.getTopLevelAncestor();
   }

   @Override
   public void mouseExited(MouseEvent evt) {
   }

   @Override
   public void mouseReleased(MouseEvent evt) {
   }

   @Override
   public void mouseClicked(MouseEvent evt) {
   }

   @Override
   public void mouseEntered(MouseEvent evt) {
   }

   @Override
   public void mousePressed(MouseEvent evt) {
      Point point = evt.getPoint();
      Point p = ((java.awt.Component)evt.getSource()).getLocationOnScreen();
      point.x = point.x + p.x;
      point.y = point.y + p.y;
      this.idDetails(point);
   }

   private void idDetails(Point point) {
      if (this.idDialog == null) {
         Window win = SwingUtilities.windowForComponent(this);
         this.idDialog = new IDDialog((JFrame)win);
         this.idDialog.setActionListener(this);
         String lpath = LUtil.getDir();
         File f = LUtil.getTheDetailsFile(this.getClass());
         String ID = this.idLabel.getText();
         if (!f.exists()) {
            return;
         }

         try {
            DataInputStream lData = new DataInputStream(new FileInputStream(f));
            StringBuffer buf = new StringBuffer();
            String urlString = null;

            String dataBuffer;
            while ((dataBuffer = lData.readLine()) != null) {
               if (dataBuffer.startsWith("http")) {
                  urlString = dataBuffer;
                  break;
               }

               buf.append(dataBuffer);
               buf.append("\n");
            }

            this.idDialog.showHelpMessage(buf.toString(), urlString, point);
         } catch (Exception var10) {
            System.out.println("Unable to read Unique ID details ");
            var10.printStackTrace();
         }
      } else {
         this.idDialog.disappear();
         this.idDialog = null;
      }
   }

   private void setUniqueID() {
      String machineID = LUtil.getUniqueID();
      this.mIDTextField.setText(machineID);
      this.idLabel.setText(ToolsUtils.getString("Your Unique Machine ID is"));
   }

   @Override
   public void actionPerformed(ActionEvent aEvtArg) {
      if (aEvtArg.getActionCommand().equals("DISAPPEARED")) {
         this.idDialog.dispose();
         this.idDialog = null;
      }
   }

   class browseButton_fileTextField_conn implements ActionListener, Serializable {
      @Override
      public void actionPerformed(ActionEvent arg0) {
         JFileChooser fileChooser = new JFileChooser();
         fileChooser.setCurrentDirectory(new File(System.getProperty("user.dir")));
         fileChooser.setFileSelectionMode(0);
         fileChooser.setDialogTitle(ToolsUtils.getString("Select License File"));
         fileChooser.removeChoosableFileFilter(fileChooser.getFileFilter());
         fileChooser.addChoosableFileFilter(new PatchFilter("xml"));
         int fileChoosen = fileChooser.showOpenDialog(LUIFirstScreen.this.getFrame());
         if (fileChoosen == 0) {
            File selFile = fileChooser.getSelectedFile();
            String fileAbsolutePath = selFile.getAbsolutePath();
            if (fileAbsolutePath != null) {
               LUIFirstScreen.this.fileTextField.setText(fileAbsolutePath);
            }
         }
      }
   }

   class oldCheckBox_fileTextField_conn implements ItemListener, Serializable {
      @Override
      public void itemStateChanged(ItemEvent arg0) {
         int i = arg0.getStateChange();
         if (i == 1) {
            LUIFirstScreen.this.fileTextField.setEnabled(false);
            LUIFirstScreen.this.fileTextField.setEditable(false);
            LUIFirstScreen.this.browseButton.setEnabled(false);
         } else if (i == 2) {
            LUIFirstScreen.this.fileTextField.setEnabled(true);
            LUIFirstScreen.this.fileTextField.setEditable(true);
            LUIFirstScreen.this.browseButton.setEnabled(true);
         }
      }
   }
}
