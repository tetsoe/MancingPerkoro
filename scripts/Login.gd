extends Control

var username_edit: LineEdit
var password_edit: LineEdit
var status_label: Label
var credits_panel: Control
var _scale: float = 1.0

func _ready() -> void:
	_build_ui()
	AudioManager.play_music("login")

func _build_ui() -> void:
	var win = DisplayServer.window_get_size()
	if win.y > win.x * 1.2:
		_scale = 1.5
	elif win.x < 900:
		_scale = 1.15
	else:
		_scale = 1.0
	var s = _scale

	# Background.
	var bg = TextureRect.new()
	bg.texture = load("res://assets/tiles/grass-flowers.png")
	bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	bg.stretch_mode = TextureRect.STRETCH_SCALE
	bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(bg)
	var shade = ColorRect.new()
	shade.color = Color(0.05, 0.12, 0.18, 0.45)
	shade.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(shade)

	# Centered panel.
	var center = CenterContainer.new()
	center.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(center)

	var panel_w = int(460 * s)
	var panel_h = int(440 * s)
	var panel = Control.new()
	panel.custom_minimum_size = Vector2(panel_w, panel_h)
	center.add_child(panel)

	var panel_bg = TextureRect.new()
	panel_bg.texture = load("res://assets/ui/panel.png")
	panel_bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	panel_bg.stretch_mode = TextureRect.STRETCH_SCALE
	panel_bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	panel.add_child(panel_bg)

	var margin = MarginContainer.new()
	margin.set_anchors_preset(Control.PRESET_FULL_RECT)
	margin.add_theme_constant_override("margin_left", int(34 * s))
	margin.add_theme_constant_override("margin_right", int(34 * s))
	margin.add_theme_constant_override("margin_top", int(28 * s))
	margin.add_theme_constant_override("margin_bottom", int(24 * s))
	panel.add_child(margin)

	var vbox = VBoxContainer.new()
	vbox.add_theme_constant_override("separation", int(10 * s))
	margin.add_child(vbox)

	var top_spacer = Control.new()
	top_spacer.custom_minimum_size = Vector2(0, int(6 * s))
	vbox.add_child(top_spacer)

	var title = Label.new()
	title.text = "Mancing Perkoro"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", int(32 * s))
	title.add_theme_color_override("font_color", Color(0.98, 0.92, 0.6))
	title.add_theme_color_override("font_outline_color", Color(0.05, 0.08, 0.12))
	title.add_theme_constant_override("outline_size", 3)
	vbox.add_child(title)

	var subtitle = Label.new()
	subtitle.text = "Petualangan memancing online"
	subtitle.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	subtitle.add_theme_font_size_override("font_size", int(15 * s))
	subtitle.add_theme_color_override("font_color", Color(0.18, 0.2, 0.28))
	vbox.add_child(subtitle)

	var spacer = Control.new()
	spacer.custom_minimum_size = Vector2(0, int(8 * s))
	vbox.add_child(spacer)

	var ul = Label.new()
	ul.text = "Username"
	ul.add_theme_font_size_override("font_size", int(15 * s))
	ul.add_theme_color_override("font_color", Color(0.12, 0.12, 0.16))
	vbox.add_child(ul)
	username_edit = LineEdit.new()
	username_edit.placeholder_text = "Masukkan username"
	username_edit.custom_minimum_size = Vector2(0, int(40 * s))
	username_edit.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	vbox.add_child(username_edit)

	var pl = Label.new()
	pl.text = "Password"
	pl.add_theme_font_size_override("font_size", int(15 * s))
	pl.add_theme_color_override("font_color", Color(0.12, 0.12, 0.16))
	vbox.add_child(pl)
	password_edit = LineEdit.new()
	password_edit.placeholder_text = "Masukkan password"
	password_edit.secret = true
	password_edit.custom_minimum_size = Vector2(0, int(40 * s))
	password_edit.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	vbox.add_child(password_edit)

	var btn_row = HBoxContainer.new()
	btn_row.add_theme_constant_override("separation", int(12 * s))
	vbox.add_child(btn_row)
	var btn_login = _make_button("Masuk")
	btn_login.pressed.connect(_on_login)
	btn_row.add_child(btn_login)
	var btn_reg = _make_button("Daftar")
	btn_reg.pressed.connect(_on_register)
	btn_row.add_child(btn_reg)

	status_label = Label.new()
	status_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	status_label.custom_minimum_size = Vector2(0, int(44 * s))
	status_label.add_theme_font_size_override("font_size", int(14 * s))
	status_label.add_theme_color_override("font_color", Color(0.95, 0.3, 0.3))
	vbox.add_child(status_label)

	var cred_btn = _make_button("Kredit")
	cred_btn.custom_minimum_size = Vector2(0, int(38 * s))
	cred_btn.pressed.connect(_toggle_credits)
	vbox.add_child(cred_btn)

	_build_credits_panel()

func _make_button(text: String) -> Button:
	var b = Button.new()
	b.text = text
	b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b.custom_minimum_size = Vector2(0, int(44 * _scale))
	var tex = load("res://assets/ui/button-blue-normal.png")
	if tex:
		var sb = StyleBoxTexture.new()
		sb.texture = tex
		sb.content_margin_left = int(12 * _scale)
		sb.content_margin_right = int(12 * _scale)
		sb.content_margin_top = int(6 * _scale)
		sb.content_margin_bottom = int(6 * _scale)
		b.add_theme_stylebox_override("normal", sb)
		var sbh = StyleBoxTexture.new()
		sbh.texture = tex
		sbh.content_margin_left = int(12 * _scale)
		sbh.content_margin_right = int(12 * _scale)
		sbh.content_margin_top = int(6 * _scale)
		sbh.content_margin_bottom = int(6 * _scale)
		b.add_theme_stylebox_override("hover", sbh)
		var sbp = StyleBoxTexture.new()
		sbp.texture = tex
		sbp.content_margin_left = int(12 * _scale)
		sbp.content_margin_right = int(12 * _scale)
		sbp.content_margin_top = int(6 * _scale)
		sbp.content_margin_bottom = int(6 * _scale)
		b.add_theme_stylebox_override("pressed", sbp)
	b.add_theme_color_override("font_color", Color(1, 1, 1))
	b.add_theme_font_size_override("font_size", int(16 * _scale))
	return b

func _on_login() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password."
		return
	var res = await Network.http_post("/api/login", {"username": u, "password": p})
	if res.has("error"):
		status_label.text = "Gagal terhubung ke server."
		return
	if not res.has("data"):
		status_label.text = "Gagal terhubung ke server."
		return
	var data = res.data
	if data is Dictionary and data.has("error"):
		status_label.text = String(data.error)
		return
	if not (data is Dictionary and data.has("token") and data.has("player")):
		status_label.text = "Login gagal."
		return
	GameState.player_name = u
	if data.has("token"):
		GameState.token = data.token
	var has_char = data.has("player") and data.player is Dictionary and data.player.has("character") and data.player.character is Dictionary and not data.player.character.is_empty()
	if has_char:
		get_tree().change_scene_to_file("res://scenes/World.tscn")
	else:
		get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")

func _on_register() -> void:
	var u = username_edit.text.strip_edges()
	var p = password_edit.text
	if u == "" or p == "":
		status_label.text = "Isi username dan password."
		return
	var res = await Network.http_post("/api/register", {"username": u, "password": p})
	if res.has("error"):
		status_label.text = "Gagal terhubung ke server."
		return
	if not res.has("data"):
		status_label.text = "Gagal terhubung ke server."
		return
	var data = res.data
	if data is Dictionary and data.has("error"):
		status_label.text = String(data.error)
		return
	if not (data is Dictionary and data.has("token") and data.has("player")):
		status_label.text = "Daftar gagal."
		return
	GameState.player_name = u
	if data.has("token"):
		GameState.token = data.token
	get_tree().change_scene_to_file("res://scenes/CharacterCreate.tscn")

func _toggle_credits() -> void:
	credits_panel.visible = not credits_panel.visible

func _build_credits_panel() -> void:
	credits_panel = Control.new()
	credits_panel.set_anchors_preset(Control.PRESET_FULL_RECT)
	credits_panel.visible = false
	var dim = ColorRect.new()
	dim.color = Color(0, 0, 0, 0.6)
	dim.set_anchors_preset(Control.PRESET_FULL_RECT)
	credits_panel.add_child(dim)

	var center = CenterContainer.new()
	center.set_anchors_preset(Control.PRESET_FULL_RECT)
	credits_panel.add_child(center)

	var panel = Control.new()
	panel.custom_minimum_size = Vector2(int(560 * _scale), int(460 * _scale))
	center.add_child(panel)
	var pbg = TextureRect.new()
	pbg.texture = load("res://assets/ui/panel.png")
	pbg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	pbg.stretch_mode = TextureRect.STRETCH_SCALE
	pbg.set_anchors_preset(Control.PRESET_FULL_RECT)
	panel.add_child(pbg)
	var pm = MarginContainer.new()
	pm.set_anchors_preset(Control.PRESET_FULL_RECT)
	pm.add_theme_constant_override("margin_left", int(28 * _scale))
	pm.add_theme_constant_override("margin_right", int(28 * _scale))
	pm.add_theme_constant_override("margin_top", int(20 * _scale))
	pm.add_theme_constant_override("margin_bottom", int(20 * _scale))
	panel.add_child(pm)
	var vbox = VBoxContainer.new()
	vbox.add_theme_constant_override("separation", int(6 * _scale))
	pm.add_child(vbox)

	var title = Label.new()
	title.text = "Kredit"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", int(22 * _scale))
	title.add_theme_color_override("font_color", Color(0.12, 0.12, 0.16))
	vbox.add_child(title)

	var dev = Label.new()
	dev.text = "Developer: Ko Tetsoe"
	dev.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	dev.add_theme_font_size_override("font_size", int(15 * _scale))
	dev.add_theme_color_override("font_color", Color(0.15, 0.15, 0.2))
	vbox.add_child(dev)

	var rtl = RichTextLabel.new()
	rtl.bbcode_enabled = true
	rtl.fit_content = true
	rtl.scroll_active = true
	rtl.custom_minimum_size = Vector2(int(500 * _scale), int(360 * _scale))
	rtl.add_theme_font_size_override("normal_font_size", int(13 * _scale))
	rtl.text = "[b]Aset pihak ketiga[/b]\n\n" + \
		"[b]Musik latar[/b]\n" + \
		"1. Menu Chill Music - pembuat: GarageBand (OpenGameArt) - lisensi CC0 1.0\n" + \
		"2. Feel good slow ambient track with a beat - pembuat: annandistance - lisensi CC0 1.0\n" + \
		"3. Cool City - pembuat: MintoDog - lisensi CC0 1.0\n" + \
		"4. Flowerbed Fields [Loop] - pembuat: Zane Little Music - lisensi CC0 1.0\n\n" + \
		"[b]Efek suara[/b]\n" + \
		"Kenney UI Audio - pembuat: Kenney (kenney.nl) - lisensi CC0 1.0\n\n" + \
		"[b]Aset gambar[/b]\n" + \
		"Aset bawaan proyek (ubin, karakter, antarmuka) - sumber asli tidak tercatat di repositori ini.\n" + \
		"Icon aplikasi (ikan): Swimming Fish - pembuat: You're Perfect Studio (OpenGameArt) - lisensi CC0 1.0.\n"
	vbox.add_child(rtl)

	var close_btn = _make_button("Tutup")
	close_btn.pressed.connect(func(): credits_panel.visible = false)
	vbox.add_child(close_btn)

	add_child(credits_panel)