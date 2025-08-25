package com.bbsod.demo;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.exporter.otlp.logs.OtlpGrpcLogRecordExporter;
import io.opentelemetry.exporter.otlp.metrics.OtlpGrpcMetricExporter;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.logs.SdkLoggerProvider;
import io.opentelemetry.sdk.logs.export.BatchLogRecordProcessor;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.metrics.export.PeriodicMetricReader;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.bridge.SLF4JBridgeHandler;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MyServlet extends HttpServlet {
    private static final String INSTRUMENTATION_NAME = MyServlet.class.getName();
    private static final String OTLP_GRPC_ENDPOINT = "http://ht-otel-collector:4317";
    private final Meter meter;
    private final Tracer tracer;
    private final LongCounter requestCounter;
    private final LongCounter dbRequestCounter;
    private static final java.util.logging.Logger julLogger = java.util.logging.Logger.getLogger("jul-logger");
    private Context parentContext;

    // Constructor
    public MyServlet() {
        OpenTelemetry openTelemetry = initOpenTelemetry();

        this.meter = openTelemetry.getMeter(INSTRUMENTATION_NAME);
        this.requestCounter = meter.counterBuilder("app.request.requests")
            .setDescription("Counts HTTP requests")
            .build();
        this.dbRequestCounter = meter.counterBuilder("app.db.db_requests")
            .setDescription("Counts DB requests")
            .build();

        this.tracer = openTelemetry.getTracer(INSTRUMENTATION_NAME);

        // Install OpenTelemetry in logback appender
        OpenTelemetryAppender.install(openTelemetry);
        // Install SLF4JBridgeHandler to route JUL logs to SLF4J
        SLF4JBridgeHandler.removeHandlersForRootLogger();
        SLF4JBridgeHandler.install();
    }

    static OpenTelemetry initOpenTelemetry() {
        // Setup resource with service.name
        Resource resource = Resource.create(Attributes.of(AttributeKey.stringKey("service.name"), "tomcat-service"));

        // Metrics
        OtlpGrpcMetricExporter metricExporter = OtlpGrpcMetricExporter.builder()
            .setEndpoint(OTLP_GRPC_ENDPOINT)
            .build();

        PeriodicMetricReader metricReader = PeriodicMetricReader.builder(metricExporter)
            .setInterval(java.time.Duration.ofSeconds(10))
            .build();

        SdkMeterProvider meterProvider = SdkMeterProvider.builder()
            .setResource(resource)
            .registerMetricReader(metricReader)
            .build();

        // Tracing
        OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder()
            .setEndpoint(OTLP_GRPC_ENDPOINT)
            .build();

        SimpleSpanProcessor spanProcessor = SimpleSpanProcessor.builder(spanExporter).build();

        SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
            .setResource(resource)
            .addSpanProcessor(spanProcessor)
            .build();

        // Logging
        OtlpGrpcLogRecordExporter otlpGrpcLogRecordExporter = OtlpGrpcLogRecordExporter.builder()
            .setEndpoint(OTLP_GRPC_ENDPOINT)
            .build();

        BatchLogRecordProcessor batchLogRecordProcessor = BatchLogRecordProcessor.builder(otlpGrpcLogRecordExporter)
            .build();

        SdkLoggerProvider loggerProvider = SdkLoggerProvider.builder()
            .setResource(resource)
            .addLogRecordProcessor(batchLogRecordProcessor)
            .build();

        OpenTelemetrySdk sdk = OpenTelemetrySdk.builder()
            .setMeterProvider(meterProvider)
            .setTracerProvider(tracerProvider)
            .setLoggerProvider(loggerProvider)
            .build();

        // Making sure to close the SDK on shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(sdk::close));

        return sdk;
    }

    static SdkMeterProvider initSdkMeterProvider(Resource resource) {
        OtlpGrpcMetricExporter metricExporter = OtlpGrpcMetricExporter.builder()
            .setEndpoint(OTLP_GRPC_ENDPOINT)
            .build();

        PeriodicMetricReader metricReader = PeriodicMetricReader.builder(metricExporter)
            .setInterval(java.time.Duration.ofSeconds(10))
            .build();

        return SdkMeterProvider.builder()
            .setResource(resource)
            .registerMetricReader(metricReader)
            .build();
    }

    static SdkTracerProvider initSdkTracerProvider(Resource resource) {
        OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder()
            .setEndpoint(OTLP_GRPC_ENDPOINT)
            .build();

        SimpleSpanProcessor spanProcessor = SimpleSpanProcessor.builder(spanExporter).build();

        return SdkTracerProvider.builder()
            .setResource(resource)
            .addSpanProcessor(spanProcessor)
            .build();
    }

    static SdkLoggerProvider initSdkLoggerProvider(Resource resource) {
        OtlpGrpcLogRecordExporter otlpGrpcLogRecordExporter = OtlpGrpcLogRecordExporter.builder()
            .setEndpoint(OTLP_GRPC_ENDPOINT)
            .build();

        BatchLogRecordProcessor batchLogRecordProcessor = BatchLogRecordProcessor.builder(otlpGrpcLogRecordExporter)
            .build();

        return SdkLoggerProvider.builder()
            .setResource(resource)
            .addLogRecordProcessor(batchLogRecordProcessor)
            .build();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Start parent span for the request
        Span parentSpan = tracer.spanBuilder("GetRequest")
//            .setSpanKind(SpanKind.SERVER)
            .setNoParent()
            .startSpan();
        parentSpan.makeCurrent();
        parentContext = Context.current().with(parentSpan);

        // Increment Metrics request counter
        requestCounter.add(1, Attributes.of(AttributeKey.stringKey("method"), "GET"));

        List<JSONObject> dataList = new ArrayList<>();
        PrintWriter out = response.getWriter();
        response.setContentType("text/html");

        // Start a span for the sleep operation
        Span sleepSpan = tracer.spanBuilder("SleepForTwoSeconds")
            .setSpanKind(SpanKind.INTERNAL)
            .setParent(parentContext)
            .startSpan();

        // Sleep for 2 seconds
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        } finally {
            // End the sleep span
            sleepSpan.end();
        }

        // Establish database connection and get data
        // Increment Metrics DB request counter
        dbRequestCounter.add(1, Attributes.of(AttributeKey.stringKey("db.system"), "mysql"));
        // Start a span for the database operation
        Span dbSpan = tracer.spanBuilder("DatabaseQuery")
            .setSpanKind(SpanKind.CLIENT)
            .setParent(parentContext)
            .startSpan();

        // JDBC connection parameters
        String jdbcUrl = "jdbc:mysql://ht-mysql:3306/mydatabase";
        String jdbcUser = "myuser";
        String jdbcPassword = "mypassword";
        String dbDriverClassName = "com.mysql.cj.jdbc.Driver";

        try {
            julLogger.info("DB Connection initiated");
            // Load MySQL JDBC Driver
            Class.forName(dbDriverClassName);

            // Establish connection
            Connection connection = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword);

            // Create a statement
            Statement statement = connection.createStatement();

            // Execute a query
            String query = "SELECT * FROM mytable";
            ResultSet resultSet = statement.executeQuery(query);

            // Build web page
            out.println("<html><body>");
            out.println("<h1>Database Results</h1>");
            out.println("<table border='1'>");
            out.println("<tr><th>ID</th><th>Name</th><th>Age</th></tr>");

            while (resultSet.next()) {
                int id = resultSet.getInt("id");
                String name = resultSet.getString("name");
                int age = resultSet.getInt("age");
                out.println("<tr><td>" + id + "</td><td>" + name + "</td><td>" + age
                        + "</td></tr>");

                JSONObject dataObject = new JSONObject();
                dataObject.put("id", id);
                dataObject.put("name", name);
                dataObject.put("age", age);
                dataList.add(dataObject);

            }
            out.println("</table>");
        } catch (ClassNotFoundException e) {
            System.out.println("MySQL JDBC Driver not found.");
            e.printStackTrace();
        } catch (SQLException e) {
            System.out.println("Connection failed.");
            e.printStackTrace();
        } catch (Exception e) {
            e.printStackTrace();
            out.println("<h2>Error: " + e.getMessage() + "</h2>");
        } finally {
            // End the DB span
            dbSpan.end();
        }

        // Make a request to the Python microservice
        String averageAge = getAverageAge(dataList);
        out.println("<h2>Average Age: " + averageAge + "</h2>");
        out.println("</body></html>");
    }

    private String getAverageAge(List<JSONObject> dataList) throws IOException {
        // Start a span for the HTTP client operation
        Span computeSpan = tracer.spanBuilder("ComputeRequest")
            .setSpanKind(SpanKind.CLIENT)
            .setParent(parentContext)
            .startSpan();

        Context traceContext = Context.current().with(computeSpan);

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            HttpPost httpPost = new HttpPost("http://ht-python-service:5000/compute_average_age");
            httpPost.setHeader("Content-Type", "application/json");

            JSONObject requestData = new JSONObject();
            requestData.put("data", new JSONArray(dataList));

            StringEntity entity = new StringEntity(requestData.toString());
            httpPost.setEntity(entity);

            // W3C Trace Context Propagation
            W3CTraceContextPropagator traceContextPropagator = W3CTraceContextPropagator.getInstance();
            traceContextPropagator.inject(traceContext, httpPost, HttpPost::setHeader);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                String responseString = EntityUtils.toString(response.getEntity());
                JSONObject responseJson = new JSONObject(responseString);
                return responseJson.get("average_age").toString();
            } catch (ParseException e) {
              throw new RuntimeException(e);
            }
        } finally {
            computeSpan.end();
        }
    }
}
