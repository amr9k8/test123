package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.zoho.tools.CertificateUtil;
import com.zoho.tools.util.NetworkUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Desktop.Action;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.event.HyperlinkEvent.EventType;
import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTML.Tag;

public class ImportCertificateDialog extends JDialog {
   private static final Logger LOGGER = Logger.getLogger(ImportCertificateDialog.class.getName());
   private static final Color DEFAULT_BACKGROUND_COLOR = UIManager.getColor("Panel.background");
   private boolean initialized = false;
   JDialog currentComponent;
   DevelopmentWarningPanel developmentWarningPanel = new DevelopmentWarningPanel(DevelopmentWarningPanel.Context.CERTIFICATE);
   JPanel importCertPanel = new JPanel();
   JPanel importCertBottomPanel = new JPanel();
   JLabel importCertImage = new JLabel();
   JLabel importCertLabel = new JLabel();
   JTextArea importCertInfoText = new JTextArea();
   JButton importCertButton = new JButton();
   JButton browseCert = new JButton();
   JButton backButton = new JButton();
   JTextField importCertPath = new JTextField();
   GridBagConstraints cons = new GridBagConstraints();
   static final Insets PANEL_INSETS = new Insets(20, 5, 10, 5);
   static final Insets INPUT_INSETS = new Insets(5, 4, 5, 5);
   static final Insets ICON_INSETS = new Insets(5, 15, 5, 5);
   static final Insets LABEL_INSETS = new Insets(15, 10, 5, 15);
   static final Insets TEXT_INSETS = new Insets(5, 10, 5, 5);

   public ImportCertificateDialog() {
      this.currentComponent = this;
      this.pack();
   }

   @Override
   public void setVisible(boolean visible) {
      if (visible) {
         this.init();
      }

      super.setVisible(visible);
   }

   private void init() {
      if (!this.initialized) {
         this.setSize(this.getPreferredSize().width + 525, this.getPreferredSize().height + 240);
         this.setMinimumSize(new Dimension(this.getPreferredSize().width + 525, this.getPreferredSize().height + 240));
         Assorted.positionTheWindow(this, "Center");
         this.setLocation(Assorted.screenCenter.x - this.getSize().width / 2, Assorted.screenCenter.y - this.getSize().height / 2 - 140);
         this.setResizable(true);
         this.setTitle(CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE));
         Container container = this.getContentPane();
         container.setLayout(new BorderLayout());
         this.initComponents();
         this.initContainer(container);
         this.initActions();
         this.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evt) {
               ImportCertificateDialog.this.setVisible(false);
               ImportCertificateDialog.this.dispose();
            }
         });
         this.setModal(true);
         this.initialized = true;
      }
   }

   void initComponents() {
      this.importCertPath.setHorizontalAlignment(2);
      this.importCertPath.setFont(new Font("SansSerif", 0, 12));
      this.importCertPath.setMinimumSize(new Dimension(4, 24));
      this.importCertPath.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
      this.importCertPath.setPreferredSize(new Dimension(4, 24));
      this.browseCert.setFont(new Font("SansSerif", 0, 12));
      this.browseCert.setHorizontalTextPosition(4);
      this.browseCert.setText(CommonUtil.getString("Browse"));
      this.browseCert.setMnemonic('b');
      this.importCertImage.setHorizontalAlignment(2);
      this.importCertImage.setFont(UpdateManagerUtil.getFont());
      this.importCertImage.setForeground(Color.BLACK);
      this.importCertImage.setHorizontalTextPosition(4);
      this.importCertImage.setVerticalTextPosition(0);
      this.importCertImage.setVerticalAlignment(0);
      this.importCertImage.setIcon(Utility.findImage("./com/adventnet/tools/update/installer/images/import.png", null, true));
      this.importCertLabel.setHorizontalAlignment(2);
      this.importCertLabel.setForeground(Color.BLACK);
      this.importCertLabel.setHorizontalTextPosition(4);
      this.importCertLabel.setText(CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE).toUpperCase());
      this.importCertLabel.setFont(UpdateManagerUtil.getBoldFont());
      this.importCertInfoText.setFont(UpdateManagerUtil.getFont());
      this.importCertInfoText.setForeground(Color.BLACK);
      this.importCertInfoText.setBackground(DEFAULT_BACKGROUND_COLOR);
      this.importCertInfoText.setLineWrap(true);
      this.importCertInfoText.setWrapStyleWord(true);
      this.importCertInfoText.setEditable(false);
      this.importCertInfoText.setText(CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE_DESCRIPTION));
      this.importCertButton.setFont(new Font("SansSerif", 0, 12));
      this.importCertButton.setHorizontalTextPosition(4);
      this.importCertButton.setText(CommonUtil.getString(MessageConstants.IMPORT));
      this.importCertButton.setEnabled(false);
      this.backButton.setFont(new Font("SansSerif", 0, 12));
      this.backButton.setHorizontalTextPosition(4);
      this.backButton.setText(CommonUtil.getString(MessageConstants.BACK));
   }

   void initActions() {
      this.browseCert.addActionListener(new ImportCertificateDialog.BrowseCertificateButtonAction());
      this.importCertPath.addKeyListener(new ImportCertificateDialog.ImportCertificatePathAction());
      this.importCertButton.addActionListener(new ImportCertificateDialog.ImportCertificateButtonAction());
      this.backButton.addActionListener(new ImportCertificateDialog.BackButtonAction());
      this.developmentWarningPanel.advancedButton.addActionListener(new ImportCertificateDialog.AdvancedButtonAction());
      this.developmentWarningPanel.proceedButton.addActionListener(new ImportCertificateDialog.ProceedButtonAction());
   }

   void initContainer(Container container) {
      container.add(this.importCertPanel, "Center");
      this.importCertPanel.setLayout(new GridBagLayout());
      this.setConstraints(0, 0, 1, 2, 0.0, 0.0, 10, 1, ICON_INSETS, 0, 0);
      this.importCertPanel.add(this.importCertImage, this.cons);
      this.setConstraints(1, 0, 1, 1, 0.1, 0.0, 10, 2, LABEL_INSETS, 0, 0);
      this.importCertPanel.add(this.importCertLabel, this.cons);
      this.setConstraints(1, 1, 2, 1, 0.0, 0.0, 10, 2, LABEL_INSETS, 0, 0);
      if (this.importCertInfoText.getText().contains("${cert.url")) {
         String desc = this.importCertInfoText.getText();
         String placeHolder = desc.substring(desc.indexOf("${cert.url"));
         placeHolder = placeHolder.substring(0, placeHolder.indexOf("}") + 1);
         String alias = CommonUtil.getString(MessageConstants.HERE);
         if (placeHolder.contains("[") && placeHolder.contains("]}")) {
            alias = placeHolder.substring(placeHolder.indexOf("[") + 1);
            alias = alias.substring(0, alias.indexOf("]}"));
         }

         String html = "<a href=\"" + UpdateManagerUtil.CERT_URL + "\">" + alias + "</a>";
         String descPrefix = desc.substring(0, desc.indexOf("${cert.url")).replaceAll("<.*?>", "");
         String descSuffix = desc.substring(desc.indexOf("]}") + 2).replaceAll("<.*?>", "");
         JEditorPane importCertInfoHTML = new JEditorPane() {
            @Override
            public String getToolTipText(MouseEvent evt) {
               String text = null;
               if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Action.BROWSE)) {
                  int pos = this.viewToModel(evt.getPoint());
                  if (pos >= 0) {
                     HTMLDocument hdoc = (HTMLDocument)this.getDocument();
                     Element e = hdoc.getCharacterElement(pos);
                     AttributeSet a = e.getAttributes();
                     SimpleAttributeSet value = (SimpleAttributeSet)a.getAttribute(Tag.A);
                     if (value != null) {
                        text = CommonUtil.getString(MessageConstants.CLICK_TO_COPY);
                     }
                  }
               }

               return text;
            }
         };
         importCertInfoHTML.setContentType("text/html");
         importCertInfoHTML.setText(descPrefix + html + descSuffix);
         importCertInfoHTML.setOpaque(false);
         importCertInfoHTML.setFont(UpdateManagerUtil.getFont());
         String bodyRule = "body { font-family: "
            + UpdateManagerUtil.getFont().getFamily()
            + "; "
            + "font-size: "
            + UpdateManagerUtil.getFont().getSize()
            + "pt; }";
         ((HTMLDocument)importCertInfoHTML.getDocument()).getStyleSheet().addRule(bodyRule);
         importCertInfoHTML.setEditable(false);
         importCertInfoHTML.addHyperlinkListener(new HyperlinkListener() {
            @Override
            public void hyperlinkUpdate(HyperlinkEvent hyperlinkEvent) {
               if (hyperlinkEvent.getEventType() == EventType.ACTIVATED) {
                  if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Action.BROWSE)) {
                     Desktop desktop = Desktop.getDesktop();

                     try {
                        URI uri = new URI(UpdateManagerUtil.CERT_URL);
                        desktop.browse(uri);
                        return;
                     } catch (URISyntaxException | IOException var5) {
                        ImportCertificateDialog.LOGGER.log(Level.WARNING, var5.getMessage(), (Throwable)var5);
                        ImportCertificateDialog.LOGGER.log(Level.WARNING, "Browse action failed. Hence using Copy Action");
                     }
                  }

                  StringSelection stringSelection = new StringSelection(UpdateManagerUtil.CERT_URL);
                  Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
                  clipboard.setContents(stringSelection, null);
                  String message = CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE_URL_COPIED_TO_CLIPBOARD);
                  if (message.contains("${cert.url}")) {
                     message = message.replace("${cert.url}", UpdateManagerUtil.CERT_URL);
                  }

                  UMOptionPane.showInformationDialog(ImportCertificateDialog.this.importCertPanel, message);
               }
            }
         });
         ToolTipManager.sharedInstance().registerComponent(importCertInfoHTML);
         this.importCertPanel.add(importCertInfoHTML, this.cons);
      } else {
         this.importCertPanel.add(this.importCertInfoText, this.cons);
      }

      this.setConstraints(1, 2, 1, 1, 0.1, 0.0, 10, 2, INPUT_INSETS, 0, 0);
      this.importCertPanel.add(this.importCertPath, this.cons);
      this.setConstraints(2, 2, 1, 1, 0.0, 0.0, 10, 2, TEXT_INSETS, 0, 0);
      this.importCertPanel.add(this.browseCert, this.cons);
      this.setConstraints(0, 3, 0, 1, 0.0, 0.0, 10, 2, PANEL_INSETS, 0, 0);
      this.importCertPanel.add(this.importCertBottomPanel, this.cons);
      this.setConstraints(0, 4, 0, 0, 0.0, 0.0, 10, 2, PANEL_INSETS, 0, 0);
      this.importCertPanel.add(this.developmentWarningPanel, this.cons);
      this.developmentWarningPanel.setVisible(false);
      this.importCertBottomPanel.setLayout(new FlowLayout(2, 5, 5));
      this.importCertBottomPanel.add(this.backButton);
      this.importCertBottomPanel.add(this.importCertButton);
   }

   private void importCertificate(String importCertFile) {
      try {
         String password = UpdateManager.getInstanceConfig().getKeyStorePassword();
         CertificateUtil.importCertificate(importCertFile, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", password);
         String alias = CertificateUtil.getAlias(importCertFile, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", password);
         LOGGER.log(Level.INFO, "Certificate imported with alias {0}.", alias);
         UpdateManagerUtil.audit("Certificate imported with alias " + alias);
         UMOptionPane.showInformationDialog(this.currentComponent, CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE_SUCCESS));
         this.dispose();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
         UMOptionPane.showErroDialog(this.currentComponent, CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE_FAILED));
      }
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

   class AdvancedButtonAction implements ActionListener {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         if (!ImportCertificateDialog.this.developmentWarningPanel.advancedDescription.isVisible()) {
            try {
               UpdateManagerUtil.audit("Pressed Advanced button for L1 consent - self signed certificate");
            } catch (IOException var3) {
               ImportCertificateDialog.LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
            }

            Dimension dimension = new Dimension(
               ImportCertificateDialog.this.importCertPanel.getSize().width, ImportCertificateDialog.this.importCertPanel.getSize().height + 70
            );
            ImportCertificateDialog.this.setSize(dimension);
            ImportCertificateDialog.this.setMinimumSize(dimension);
            ImportCertificateDialog.this.developmentWarningPanel.jSeparator.setVisible(true);
            ImportCertificateDialog.this.developmentWarningPanel.advancedDescription.setVisible(true);
            ImportCertificateDialog.this.developmentWarningPanel.buttonPanel.remove(1);
            ImportCertificateDialog.this.developmentWarningPanel.buttonPanel.add(ImportCertificateDialog.this.developmentWarningPanel.proceedButton);
         }
      }
   }

   class BackButtonAction implements ActionListener {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         ImportCertificateDialog.this.dispose();
      }
   }

   class BrowseCertificateButtonAction implements ActionListener {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         ImportCertificateDialog.this.browseCert.setEnabled(false);
         ImportCertificateDialog.this.setCursor(new Cursor(3));
         JFileChooser fileChooser = new JFileChooser();
         fileChooser.setCurrentDirectory(new File(System.getProperty("user.dir")));
         fileChooser.setFileSelectionMode(0);
         fileChooser.setDialogTitle(CommonUtil.getString(MessageConstants.SELECT_FILE));
         fileChooser.removeChoosableFileFilter(fileChooser.getFileFilter());
         fileChooser.addChoosableFileFilter(new CertificateFilter());
         int fileChosen = fileChooser.showOpenDialog(ImportCertificateDialog.this.currentComponent);
         ImportCertificateDialog.this.browseCert.setEnabled(true);
         if (fileChosen != 0) {
            ImportCertificateDialog.this.setCursor(new Cursor(0));
         } else {
            File selFile = fileChooser.getSelectedFile();
            if (!selFile.exists()) {
               JOptionPane.showMessageDialog(
                  ImportCertificateDialog.this.currentComponent,
                  CommonUtil.getString(MessageConstants.FILE_NOT_EXISTS),
                  CommonUtil.getString(MessageConstants.ERROR),
                  2
               );
               ImportCertificateDialog.this.setCursor(new Cursor(0));
            }

            ImportCertificateDialog.this.importCertPath.setText(selFile.getAbsolutePath().trim());
            ImportCertificateDialog.this.setCursor(new Cursor(0));
            ImportCertificateDialog.this.importCertButton.setEnabled(true);
            ImportCertificateDialog.this.importCertButton.requestFocus();
         }
      }
   }

   class ImportCertificateButtonAction implements ActionListener {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         ImportCertificateDialog.this.setCursor(new Cursor(3));
         String importCertFile = ImportCertificateDialog.this.importCertPath.getText();
         if (!new File(importCertFile).exists()) {
            UMOptionPane.showErroDialog(ImportCertificateDialog.this.currentComponent, CommonUtil.getString(MessageConstants.CERTIFICATE_NOT_EXIST));
         } else {
            ImportCertificateDialog.this.importCertButton.setEnabled(false);
            ImportCertificateDialog.this.importCertPath.setEnabled(false);
            ImportCertificateDialog.this.browseCert.setEnabled(false);

            try {
               if (!Files.exists(Paths.get(UpdateManagerUtil.getHomeDirectory(), UpdateManager.getUpdateConfPath(), "um_instance.config"))) {
                  ImportCertificateDialog.LOGGER
                     .log(
                        Level.INFO,
                        "The um_instance.config file does not exist. Deleting the keystore file if exists, to ensure the generated instance config file and keystore are in sync. Keystore file deleted :: {0}",
                        Paths.get(UpdateManagerUtil.getHomeDirectory(), UpdateManager.getUpdateConfPath(), CertificateUtil.KEYSTORE).toFile().delete()
                     );
                  UpdateManager.readInstanceConfig();
                  NetworkUtil.getProxy();
               }

               try {
                  String password = UpdateManager.getInstanceConfig().getKeyStorePassword();
                  if (CertificateUtil.isCertificateExists(importCertFile, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", password)) {
                     String alias = CertificateUtil.getAlias(importCertFile, UpdateManagerUtil.getHomeDirectory() + File.separator + "conf", password);
                     ImportCertificateDialog.LOGGER.log(Level.INFO, "Certificate already exists with alias {0}.", alias);
                     UpdateManagerUtil.audit("Certificate already exists with alias " + alias);
                     UMOptionPane.showInformationDialog(
                        ImportCertificateDialog.this.currentComponent, CommonUtil.getString(MessageConstants.CERTIFICATE_EXISTS)
                     );
                     ImportCertificateDialog.this.setCursor(new Cursor(0));
                     ImportCertificateDialog.this.dispose();
                     return;
                  }
               } catch (Exception var5) {
                  ImportCertificateDialog.LOGGER.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
               }

               if (CertificateUtil.isSelfSigned(importCertFile)) {
                  UpdateManagerUtil.audit("Attempting to get consent for Self Signed certificate");
                  Dimension dimension = new Dimension(
                     ImportCertificateDialog.this.importCertPanel.getSize().width, ImportCertificateDialog.this.importCertPanel.getSize().height + 270
                  );
                  ImportCertificateDialog.this.setSize(dimension);
                  ImportCertificateDialog.this.setMinimumSize(dimension);
                  ImportCertificateDialog.this.importCertPanel.getComponent(6).setVisible(true);
                  ImportCertificateDialog.this.importCertButton.setEnabled(false);
                  ImportCertificateDialog.this.backButton.setEnabled(false);
               } else {
                  ImportCertificateDialog.this.importCertificate(importCertFile);
               }
            } catch (Exception var6) {
               ImportCertificateDialog.LOGGER.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
               UMOptionPane.showErroDialog(ImportCertificateDialog.this.currentComponent, CommonUtil.getString(MessageConstants.IMPORT_CERTIFICATE_FAILED));
            }
         }

         ImportCertificateDialog.this.setCursor(new Cursor(0));
      }
   }

   class ImportCertificatePathAction extends KeyAdapter {
      @Override
      public void keyReleased(KeyEvent keyEvent) {
         String certFile = ImportCertificateDialog.this.importCertPath.getText().trim();
         ImportCertificateDialog.this.importCertButton.setEnabled(!certFile.equals(""));
      }
   }

   class ProceedButtonAction implements ActionListener {
      @Override
      public void actionPerformed(ActionEvent actionEvent) {
         try {
            UpdateManagerUtil.audit("Pressed Proceed button for L2 consent - self signed certificate");
            UpdateManagerUtil.audit("Consent obtained for Self Signed certificate");
         } catch (IOException var3) {
            ImportCertificateDialog.LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         }

         ImportCertificateDialog.this.setCursor(new Cursor(3));
         String importCertFile = ImportCertificateDialog.this.importCertPath.getText();
         if (!new File(importCertFile).exists()) {
            UMOptionPane.showErroDialog(ImportCertificateDialog.this.currentComponent, CommonUtil.getString(MessageConstants.CERTIFICATE_NOT_EXIST));
         } else {
            ImportCertificateDialog.this.importCertificate(importCertFile);
         }

         ImportCertificateDialog.this.setCursor(new Cursor(0));
      }
   }
}
