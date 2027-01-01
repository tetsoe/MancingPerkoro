extends Control

func _ready() -> void:
	# Go to login screen
	get_tree().call_deferred("change_scene_to_file", "res://scenes/Login.tscn")