extends Node

const SERVER_URL := "https://mancing-perkoro-server.mancingperkoro.workers.dev"

func http_get(path: String) -> Dictionary:
	var http = HTTPRequest.new()
	add_child(http)
	var err = http.request(SERVER_URL + path)
	if err != OK:
		http.queue_free()
		return {"error": "request_failed"}
	var result = await http.request_completed
	http.queue_free()
	var code = result[1]
	var body = result[3]
	var text = body.get_string_from_utf8()
	var json = JSON.new()
	var parse = json.parse(text)
	if parse != OK:
		return {"code": code, "raw": text}
	return {"code": code, "data": json.data}

func http_post(path: String, payload: Dictionary) -> Dictionary:
	var http = HTTPRequest.new()
	add_child(http)
	var headers = ["Content-Type: application/json"]
	var body = JSON.stringify(payload)
	var err = http.request(SERVER_URL + path, headers, HTTPClient.METHOD_POST, body)
	if err != OK:
		http.queue_free()
		return {"error": "request_failed"}
	var result = await http.request_completed
	http.queue_free()
	var code = result[1]
	var b = result[3]
	var text = b.get_string_from_utf8()
	var json = JSON.new()
	var parse = json.parse(text)
	if parse != OK:
		return {"code": code, "raw": text}
	return {"code": code, "data": json.data}