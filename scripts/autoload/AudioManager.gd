extends Node

var muted: bool = false
var sfx_volume: float = 1.0
var music_volume: float = 0.6
var sfx_players: Array = []
var music_player: AudioStreamPlayer
var music_tween: Tween
var current_music: String = ""

func _ready() -> void:
	for i in range(6):
		var p = AudioStreamPlayer.new()
		add_child(p)
		sfx_players.append(p)
	music_player = AudioStreamPlayer.new()
	music_player.volume_db = -80.0
	add_child(music_player)
	_load_settings()
	_apply_volumes()

func _load_settings() -> void:
	var cfg = ConfigFile.new()
	if cfg.load("user://settings.cfg") == OK:
		muted = bool(cfg.get_value("audio", "muted", false))
		sfx_volume = float(cfg.get_value("audio", "sfx_volume", 1.0))
		music_volume = float(cfg.get_value("audio", "music_volume", 0.6))

func save_settings() -> void:
	var cfg = ConfigFile.new()
	cfg.set_value("audio", "muted", muted)
	cfg.set_value("audio", "sfx_volume", sfx_volume)
	cfg.set_value("audio", "music_volume", music_volume)
	cfg.save("user://settings.cfg")

func _apply_volumes() -> void:
	for p in sfx_players:
		p.volume_db = linear_to_db(sfx_volume) if not muted else -80.0
	if music_player:
		music_player.volume_db = (linear_to_db(music_volume) if not muted else -80.0)

func set_muted(v: bool) -> void:
	muted = v
	_apply_volumes()
	save_settings()

func set_sfx_volume(v: float) -> void:
	sfx_volume = clamp(v, 0.0, 1.0)
	_apply_volumes()
	save_settings()

func set_music_volume(v: float) -> void:
	music_volume = clamp(v, 0.0, 1.0)
	_apply_volumes()
	save_settings()

func play_sfx(name: String) -> void:
	if muted or sfx_volume <= 0.0:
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
			p.volume_db = linear_to_db(sfx_volume)
			p.play()
			return
	sfx_players[0].stream = stream
	sfx_players[0].volume_db = linear_to_db(sfx_volume)
	sfx_players[0].play()

func play_music(name: String) -> void:
	if name == current_music:
		return
	current_music = name
	var stream = null
	for ext in ["ogg", "wav", "mp3"]:
		var p = "res://assets/sounds/music/" + name + "." + ext
		if ResourceLoader.exists(p):
			stream = load(p)
			break
	if stream == null:
		var fallback = "res://assets/sounds/" + name + ".wav"
		if ResourceLoader.exists(fallback):
			stream = load(fallback)
	if stream == null:
		return
	if stream is AudioStreamOggVorbis:
		stream.loop = true
	elif stream is AudioStreamWAV:
		stream.loop_mode = AudioStreamWAV.LOOP_FORWARD
	# fade out then swap
	if music_tween and music_tween.is_valid():
		music_tween.kill()
	music_tween = create_tween()
	music_tween.tween_property(music_player, "volume_db", -80.0, 0.3)
	music_tween.tween_callback(func():
		music_player.stream = stream
		music_player.play()
	)
	music_tween.tween_property(music_player, "volume_db", (linear_to_db(music_volume) if not muted else -80.0), 0.3)

func stop_music() -> void:
	if music_tween and music_tween.is_valid():
		music_tween.kill()
	music_tween = create_tween()
	music_tween.tween_property(music_player, "volume_db", -80.0, 0.3)
	music_tween.tween_callback(func(): music_player.stop())
	current_music = ""