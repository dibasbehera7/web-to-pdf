# Web-to-PDF Converter

This project converts web pages to PDF files using Playwright.

## Prerequisites
- Java 11 or higher
- Maven 3.6 or higher

## Build Instructions
To clean and build the project, run:
```bash
mvn clean package
```

## Usage
To execute the program, use the following command:
```bash
java -jar target/web-to-pdf-1.0.jar <output_folder> <web_page_url>
```

### Example
```bash
java -jar target/web-to-pdf-1.0.jar genai-system-design-interview https://bytebytego.com/courses/genai-system-design-interview/introduction-and-overview
```

## Output
The generated PDF will be saved in the specified `<output_folder>`.

## License
This project is licensed under the MIT License.