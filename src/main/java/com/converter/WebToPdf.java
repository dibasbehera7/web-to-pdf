package com.converter;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.Margin;
import com.microsoft.playwright.options.WaitUntilState;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class WebToPdf {

    public static void main(String[] args) {
        if (args.length < 2) {
            System.out.println("Usage: java -jar web-to-pdf-1.0.jar <Output_Folder_Path> <URL>");
            System.out.println("Example: java -jar web-to-pdf-1.0.jar https://bytebytego.com/courses/genai-system-design-interview/gmail-smart-compose ./my_pdfs");
            System.exit(1);
        }

        String outputDir = args[0];
        String targetUrl = args[1];
        
        // 1. Format the URL
        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
            targetUrl = "https://" + targetUrl;
        }

        // 2. Dynamically Generate the Filename from the URL
        String fileName = generateFileNameFromUrl(targetUrl);
        Path outputPath = Paths.get(outputDir, fileName);

        System.out.println("Initializing Playwright...");

        try (Playwright playwright = Playwright.create()) {
            Files.createDirectories(Paths.get(outputDir));

            Browser browser = playwright.chromium().launch();
            BrowserContext context = browser.newContext();
            Page page = context.newPage();

            System.out.println("Navigating to: " + targetUrl);
            page.navigate(targetUrl, new Page.NavigateOptions().setWaitUntil(WaitUntilState.NETWORKIDLE));

            // --- LAZY LOAD SCROLLING FIX ---
            System.out.println("Scrolling page to load hidden diagrams...");
            page.evaluate("() => document.querySelectorAll('img').forEach(img => img.setAttribute('loading', 'eager'))");
            page.evaluate("async () => {" +
                    "  await new Promise((resolve) => {" +
                    "    var totalHeight = 0;" +
                    "    var distance = 100;" +
                    "    var timer = setInterval(() => {" +
                    "      var scrollHeight = document.body.scrollHeight;" +
                    "      window.scrollBy(0, distance);" +
                    "      totalHeight += distance;" +
                    "      if(totalHeight >= scrollHeight - window.innerHeight){" +
                    "        clearInterval(timer);" +
                    "        resolve();" +
                    "      }" +
                    "    }, 50);" + 
                    "  });" +
                    "}");

            page.waitForTimeout(2000); 

            // --- THE RECTIFIED MASTER CSS FIX ---
            String cssToInject = 
                "/* 1. HIDE HEADERS, FOOTERS, AND SIDEBARS COMPLETELY */ " +
                "header, footer, nav, aside, [class*='sidebar'], [id*='sidebar'], .header, .footer, .nav, " +
                "[id*='chat'], [class*='chat'], [id*='widget'], [class*='widget'], " +
                "[id*='help'], [class*='help'], [id*='support'], [class*='support'], " +
                "[style*='position: fixed'], [style*='position: absolute'], iframe { display: none !important; width: 0 !important; height: 0 !important; } " +
                
                "/* 2. DEFEAT CSS GRID AND RECLAIM FULL PAGE WIDTH */ " +
                "*, *::before, *::after { box-sizing: border-box !important; } " +
                "body, main, article, #__next, #root, div[class*='container'], div[class*='layout'] { " +
                "    display: block !important; " + // Kills flexbox/grid sidebars
                "    width: 100% !important; " +
                "    max-width: 100% !important; " +
                "    margin-left: 0 !important; " +
                "    padding-left: 0 !important; " +
                "    grid-template-columns: 1fr !important; " + // Forces single column
                "} " +
                
                "/* 3. SHRINK IMAGES AND DIAGRAMS */ " +
                "img, svg, canvas, figure, picture { " +
                "    max-width: 100% !important; " + 
                "    height: auto !important; " +    
                "    object-fit: contain !important; " + 
                "    page-break-inside: avoid !important; " + 
                "    display: block !important; " +
                "    margin: 0 auto !important; " + 
                "} " +
                
                "/* 4. FORCE HTML TABLES TO SQUEEZE AND WRAP STRICTLY */ " +
                "table { " +
                "    width: 100% !important; " +
                "    max-width: 100% !important; " +
                "    table-layout: fixed !important; " + // This is the magic bullet for tables
                "    border-collapse: collapse !important; " +
                "} " +
                "th, td { " +
                "    word-wrap: break-word !important; " +
                "    overflow-wrap: break-word !important; " +
                "    white-space: pre-wrap !important; " + 
                "    max-width: 100% !important; " +
                "} " +
                
                "/* 5. FORCE ALL TEXT AND CODE BLOCKS TO WRAP */ " +
                "p, span, div, li, h1, h2, h3, h4, h5, h6, a, pre, code { " +
                "    white-space: pre-wrap !important; " +
                "    word-break: break-word !important; " +
                "    overflow-wrap: break-word !important; " +
                "    max-width: 100% !important; " +
                "}";

            page.addStyleTag(new Page.AddStyleTagOptions().setContent(cssToInject));

            System.out.println("Rendering page to PDF...");
            
            Page.PdfOptions pdfOptions = new Page.PdfOptions()
                    .setPath(outputPath)
                    .setFormat("A4")
                    .setPrintBackground(true)
                    .setDisplayHeaderFooter(false) 
                    .setMargin(new Margin().setTop("60px").setBottom("60px").setLeft("40px").setRight("40px"));

            page.pdf(pdfOptions);

            System.out.println("Success! Clean PDF saved to: " + outputPath.toAbsolutePath());
        } catch (Exception e) {
            System.err.println("An error occurred during conversion:");
            e.printStackTrace();
        }
    }

    private static String generateFileNameFromUrl(String urlString) {
        String fileName = "output.pdf"; 
        try {
            URI uri = new URI(urlString);
            String path = uri.getPath();

            if (path != null && !path.isEmpty() && !path.equals("/")) {
                if (path.endsWith("/")) {
                    path = path.substring(0, path.length() - 1);
                }
                int lastSlashIndex = path.lastIndexOf('/');
                if (lastSlashIndex >= 0) {
                    fileName = path.substring(lastSlashIndex + 1) + ".pdf";
                } else {
                    fileName = path + ".pdf";
                }
            } else {
                fileName = uri.getHost().replace("www.", "") + ".pdf";
            }
        } catch (Exception e) {
            System.out.println("Could not parse URL for filename, using default naming.");
            fileName = "converted_page_" + System.currentTimeMillis() + ".pdf";
        }
        
        return fileName.replaceAll("[^a-zA-Z0-9.-]", "_");
    }
}