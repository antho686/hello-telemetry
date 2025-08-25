from flask import Flask, request, jsonify
from otel_instrumentation import compute_request_counter, tracer, extract_trace_context_from_headers, logger

app = Flask(__name__)

@app.route('/compute_average_age', methods=['POST'])
def compute_average_age():
    # Increment the request counter
    compute_request_counter.add(1)

    # Extract trace context from incoming request headers
    trace_ctx = extract_trace_context_from_headers(request.headers)
    # Start a new trace span
    with tracer.start_as_current_span("compute_average_age", context=trace_ctx) as span:
        logger.info("Average age computation in progress")

        # Process the request data
        data = request.json['data']
        if not data:
            return jsonify({'error': 'No data provided'}), 400

        # Extract ages from the data
        ages = [item['age'] for item in data if 'age' in item]
        if not ages:
            return jsonify({'error': 'No age data available'}), 400

        # Compute the average age
        average_age = round(sum(ages) / len(ages), 1)

        logger.info(f"Average age computation completed. Computed average age: {average_age}")

    return jsonify({'average_age': average_age})

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5000)
