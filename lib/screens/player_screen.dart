import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/project.dart';
import '../managers/project_manager.dart';

class PlayerScreen extends StatefulWidget {
  final Project project;
  final VoidCallback onBack;

  const PlayerScreen({
    super.key,
    required this.project,
    required this.onBack,
  });

  @override
  State<PlayerScreen> createState() => _PlayerScreenState();
}

class _PlayerScreenState extends State<PlayerScreen> {
  bool _isLoading = true;
  String? _errorMessage;
  String? _compositionPath;
  int? _viewId;
  MethodChannel? _playerChannel;
  bool _isPlaying = true;
  final ProjectManager _projectManager = ProjectManager();

  @override
  void initState() {
    super.initState();
    _initializePlayer();
  }

  Future<void> _initializePlayer() async {
    try {
      // MediaComposer で統合動画を作成（シームレス再生のため）
      print('Creating composition for project: ${widget.project.name}');
      final compositionPath = await _projectManager.createComposition(widget.project);

      if (compositionPath == null) {
        setState(() {
          _errorMessage = 'Failed to create video composition';
          _isLoading = false;
        });
        return;
      }

      setState(() {
        _compositionPath = compositionPath;
        _isLoading = false;
      });

      print('Composition ready: $_compositionPath');

    } catch (e) {
      print('Player initialization error: $e');
      setState(() {
        _errorMessage = 'Failed to initialize player: $e';
        _isLoading = false;
      });
    }
  }

  @override
  void dispose() {
    _playerChannel = null;
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.black,
      body: SafeArea(
        child: Column(
          children: [
            _buildHeader(),
            Expanded(
              child: _buildVideoPlayer(),
            ),
            _buildControls(),
          ],
        ),
      ),
    );
  }

  Widget _buildHeader() {
    return Padding(
      padding: const EdgeInsets.all(16.0),
      child: Row(
        children: [
          IconButton(
            icon: const Icon(Icons.arrow_back, color: Colors.white),
            onPressed: widget.onBack,
          ),
          Expanded(
            child: Column(
              children: [
                Text(
                  widget.project.name,
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 18,
                    fontWeight: FontWeight.bold,
                  ),
                  textAlign: TextAlign.center,
                ),
                Text(
                  '${widget.project.segments.length} segments',
                  style: const TextStyle(
                    color: Colors.grey,
                    fontSize: 12,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(width: 48),
        ],
      ),
    );
  }

  Widget _buildVideoPlayer() {
    if (_errorMessage != null) {
      return Center(
        child: Text(
          _errorMessage!,
          style: const TextStyle(color: Colors.red),
          textAlign: TextAlign.center,
        ),
      );
    }

    if (_isLoading || _compositionPath == null) {
      return const Center(
        child: CircularProgressIndicator(),
      );
    }

    // ExoPlayer を使ってシームレスに再生
    return Center(
      child: AspectRatio(
        aspectRatio: 9 / 16, // 縦画面動画
        child: AndroidView(
          viewType: 'com.clipflow/exoplayer',
          creationParams: {
            'videoPath': _compositionPath,
          },
          creationParamsCodec: const StandardMessageCodec(),
          onPlatformViewCreated: (int id) {
            _viewId = id;
            _playerChannel = MethodChannel('com.clipflow/exoplayer_$id');
            print('ExoPlayer view created: $id');
          },
        ),
      ),
    );
  }

  Widget _buildControls() {
    if (_compositionPath == null || _playerChannel == null) {
      return const SizedBox(height: 100);
    }

    return Padding(
      padding: const EdgeInsets.all(32.0),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          IconButton(
            icon: Icon(
              _isPlaying ? Icons.pause : Icons.play_arrow,
              color: Colors.white,
              size: 48,
            ),
            onPressed: () async {
              try {
                final result = await _playerChannel!.invokeMethod('togglePlayPause');
                setState(() {
                  _isPlaying = result as bool;
                });
              } catch (e) {
                print('Toggle play/pause error: $e');
              }
            },
          ),
        ],
      ),
    );
  }
}