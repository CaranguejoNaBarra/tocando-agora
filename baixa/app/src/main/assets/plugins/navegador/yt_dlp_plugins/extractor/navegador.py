"""Resolve o JavaScript do YouTube no WebView do Android, muito mais rapido que o QuickJS.

Se algo aqui falhar, o yt-dlp passa sozinho para o QuickJS.
"""
import socket

from yt_dlp.extractor.youtube.jsc._builtin.ejs import EJSBaseJCP
from yt_dlp.extractor.youtube.jsc.provider import (
    JsChallengeProviderError,
    register_preference,
    register_provider,
)


@register_provider
class NavegadorJCP(EJSBaseJCP):
    PROVIDER_VERSION = '1.0'
    PROVIDER_NAME = 'navegador'
    BUG_REPORT_LOCATION = 'https://github.com/caranguejonabarra/tocando-agora/issues'
    JS_RUNTIME_NAME = 'navegador'

    def _arg(self, nome):
        return self._configuration_arg(nome, default=[''], casesense=True)[0]

    def is_available(self):
        return bool(self._arg('porta'))

    def _run_js_runtime(self, stdin, /):
        # o jogador ja tratado tem megabytes e nao e usado
        js = stdin.replace('"output_preprocessed": true', '"output_preprocessed": false').encode()
        try:
            with socket.create_connection(('127.0.0.1', int(self._arg('porta'))), timeout=60) as s:
                s.sendall(f'{self._arg("senha")} {len(js)}\n'.encode() + js)
                volta = b''.join(iter(lambda: s.recv(65536), b'')).decode()
        except OSError as e:
            raise JsChallengeProviderError(f'navegador: {e}') from e
        if not volta.startswith('{'):
            raise JsChallengeProviderError(f'navegador: {volta[:200] or "sem resposta"}')
        return volta


@register_preference(NavegadorJCP)
def _preferencia(provider, requests):
    return 2000
