extends Node

var muted: bool = false
var sfx_players: Array = []

func _ready() -> void:
	for i in range(4):
		var p = AudioStreamPlayer.new()
		add_child(p)
		sfx_players.append(p)

func play_sfx(name: String) -> void:
	if muted:
		return
	var path = "res://assets/sounds/" + name + ".wav"
	if not ResourceLoader.exists(path):
		return
	var stream = load(path)
	if stream == null:
		return
	for p in sfx_players:
		if not p.playing:
			p.stream = stream
			p.play()
			return
	# all busy, reuse first
	sfx_players[0].stream = stream
	sfx_players[0].play()

func set_muted(v: bool) -> void:
	muted = v