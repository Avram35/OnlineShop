import type { UnavailableItem } from './types'

export class ApiError extends Error {
  status: number
  fields: Record<string, string>
  unavailable: UnavailableItem[] = []
  retryAfter = 0

  constructor(status: number, message: string, fields: Record<string, string>) {
    super(message)
    this.status = status
    this.fields = fields
  }
}

function getCsrfToken() {
  const cookies = document.cookie.split('; ')
  for (const cookie of cookies) {
    if (cookie.startsWith('XSRF-TOKEN=')) {
      return cookie.substring('XSRF-TOKEN='.length)
    }
  }
  return ''
}

async function request(method: string, url: string, body?: object) {
  const headers: Record<string, string> = {}

  let requestBody: BodyInit | undefined = undefined
  if (body instanceof FormData) {
    requestBody = body
  } else if (body) {
    headers['Content-Type'] = 'application/json'
    requestBody = JSON.stringify(body)
  }

  if (method !== 'GET') {
    if (getCsrfToken() === '') {
      try {
        await fetch('/api/auth/me')
      } catch {
        throw new ApiError(0, 'Server nije dostupan. Pokušajte ponovo.', {})
      }
    }
    headers['X-XSRF-TOKEN'] = getCsrfToken()
  }

  let response
  try {
    response = await fetch('/api' + url, {
      method: method,
      headers: headers,
      body: requestBody,
    })
  } catch {
    throw new ApiError(0, 'Server nije dostupan. Pokušajte ponovo.', {})
  }

  if (response.status === 204) {
    return null
  }

  let data
  try {
    data = await response.json()
  } catch {
    data = null
  }

  if (!response.ok) {
    const message = data && data.message ? data.message : 'Došlo je do greške. Pokušajte ponovo.'
    const fields = data && data.fields ? data.fields : {}
    const error = new ApiError(response.status, message, fields)
    if (data && data.unavailable) {
      error.unavailable = data.unavailable
    }
    if (response.status === 429) {
      error.retryAfter = Number(response.headers.get('Retry-After')) || 60
    }
    if (response.status === 401 && url !== '/auth/login' && url !== '/auth/login/2fa') {
      window.dispatchEvent(new Event('sesija-istekla'))
    }
    if (response.status === 403 && message === 'Prvo uključite dvofaktorsku prijavu!') {
      window.dispatchEvent(new Event('potrebna-2fa'))
    }
    throw error
  }

  return data
}

export const api = {
  get(url: string) {
    return request('GET', url)
  },
  post(url: string, body?: object) {
    return request('POST', url, body)
  },
  put(url: string, body?: object) {
    return request('PUT', url, body)
  },
  patch(url: string, body?: object) {
    return request('PATCH', url, body)
  },
  delete(url: string, body?: object) {
    return request('DELETE', url, body)
  },
}
